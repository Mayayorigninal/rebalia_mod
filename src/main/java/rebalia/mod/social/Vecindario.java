package rebalia.mod.social;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.charla.Decires;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Ficha;
import rebalia.mod.entidad.AparienciaEnRed;
import rebalia.mod.mente.Interior;
import rebalia.mod.mente.Mente;
import rebalia.mod.mente.Personas;
import rebalia.mod.mente.Trato;
import rebalia.mod.poblacion.Mentes;
import rebalia.mod.poblacion.Poblacion;
import rebalia.mod.poblacion.Vecino;

/**
 * Los vecinos en la red social: cuentan algo de su día y comentan lo de los demás según cómo se llevan. Lo que dicen sale de
 * piezas/, con los momentos «publica», «comenta» y «responde», así que se escribe y se corrige como sus pláticas.
 */
public final class Vecindario {
    private static final int HORA = 1000;
    private static final int UN_DIA = 24 * HORA;
    /** Entre las 7 y las 22. La hora 0 del mundo son las 6. */
    private static final int EMPIEZAN = HORA;
    private static final int TERMINAN = 16 * HORA;
    /** Entre lo que alguien publica y lo que le contestan, en ticks. */
    private static final int LO_MENOS = 300;
    private static final int LO_MAS = 3600;
    private static final int DORMIDO = 1200;
    /** De cada tres, uno solo reacciona y no escribe. */
    private static final int SOLO_REACCIONA = 3;

    /** Alguien que va a contestar cuando le toque. */
    private record Pendiente(int cuando, int publicacion, String persona) {
    }

    private static final List<Pendiente> PENDIENTES = new ArrayList<>();
    private static long hora = -1;

    private Vecindario() {
    }

    static Apariencia cara(Autor autor) {
        Poblacion poblacion = RebaliaMod.poblacion();
        String id = Personas.id(autor.quien());
        Ficha ficha = poblacion == null ? null : poblacion.datos().fichas().get(id);
        boolean esElMismo = ficha != null && poblacion.mentes().pueblo().personaDe(id).equals(autor.quien());
        return esElMismo ? ficha.apariencia() : AparienciaEnRed.NINGUNA;
    }

    // ---- Quién puede ----

    /** Los adultos con mente que siguen vivos. Los niños no tienen celular. */
    private static List<Vecino> conCelular(Poblacion poblacion) {
        return poblacion.vecinos().stream().filter(vecino -> {
            Mente suya = poblacion.mentes().de(vecino);
            return suya != null && suya.esAdulto() && !vecino.falta();
        }).toList();
    }

    private static Autor autor(Vecino vecino) {
        return new Autor(vecino.poblacion().mentes().pueblo().personaDe(vecino.ficha().id()), vecino.ficha().nombre());
    }

    private static boolean duerme(Vecino vecino) {
        ServerLevel nivel = vecino.poblacion().nivel(vecino);
        if (nivel == null) {
            return true;
        }
        long ahora = Poblacion.hora(nivel);
        return vecino.plan(ahora, Poblacion.ritmo(nivel)).tramo(ahora).actividad() == Actividad.DORMIR;
    }

    // ---- Publicar ----

    public static void tick(MinecraftServer servidor) {
        Poblacion poblacion = RebaliaMod.poblacion();
        List<ServerPlayer> jugadores = servidor.getPlayerList().getPlayers();
        if (poblacion == null || jugadores.isEmpty() || !Ajustes.RED_SOCIAL.get()) {
            return;
        }
        contestar(servidor, poblacion);
        long ahora = Poblacion.hora(servidor.overworld());
        if (ahora / HORA != hora) {
            boolean siguio = hora >= 0;
            hora = ahora / HORA;
            long delDia = Math.floorMod(ahora, UN_DIA);
            if (siguio && delDia >= EMPIEZAN && delDia < TERMINAN
                    && servidor.overworld().random.nextInt(TERMINAN - EMPIEZAN) < Ajustes.PUBLICAN_LOS_VECINOS.get() * HORA) {
                publicaAlguien(servidor);
            }
        }
    }

    /** @return lo que publicó, o null si nadie tenía qué contar */
    public static Muro.Entrada publicaAlguien(MinecraftServer servidor) {
        List<ServerPlayer> jugadores = servidor.getPlayerList().getPlayers();
        List<Vecino> pueden = new ArrayList<>(conCelular(RebaliaMod.poblacion()));
        Muro.Entrada ultima = Almacen.de(servidor).muro().hoja(0, Autor::esVecino, 1).stream().findFirst().orElse(null);
        pueden.removeIf(vecino -> duerme(vecino) || ultima != null && ultima.autor().quien().equals(autor(vecino).quien()));
        if (pueden.isEmpty() || jugadores.isEmpty()) {
            return null;
        }
        RandomSource azar = servidor.overworld().random;
        Vecino quien = pueden.get(azar.nextInt(pueden.size()));
        String texto = Decires.publica(jugadores.getFirst(), quien);
        if (texto == null) {
            return null;
        }
        Muro.Entrada nueva = Publicador.publicar(servidor, autor(quien), texto, Adjunto.NINGUNO);
        invitar(servidor, nueva, quien, azar.nextInt(Math.min(2, Ajustes.COMENTAN_LOS_VECINOS.get()) + 1));
        return nueva;
    }

    // ---- Comentar ----

    /** Un jugador publicó algo: unos cuantos lo van a ver, y antes que nadie quien le quiere. */
    static void alPublicar(ServerPlayer jugador, Muro.Entrada entrada) {
        int maximo = Ajustes.COMENTAN_LOS_VECINOS.get();
        if (maximo > 0 && RebaliaMod.poblacion() != null) {
            invitar(jugador.server, entrada, null, 1 + jugador.getRandom().nextInt(maximo));
        }
    }

    private static void invitar(MinecraftServer servidor, Muro.Entrada entrada, Vecino autor, int cuantos) {
        RandomSource azar = servidor.overworld().random;
        Mentes mentes = RebaliaMod.poblacion().mentes();
        List<Vecino> pueden = new ArrayList<>(conCelular(RebaliaMod.poblacion()));
        pueden.remove(autor);
        String suyo = entrada.autor().quien();
        // La suerte se echa una sola vez por persona: si cambiara a medio ordenar, Java se detiene con un error.
        Map<Vecino, Double> ganas = new HashMap<>();
        pueden.forEach(vecino -> ganas.put(vecino, cercania(new Interior(mentes.pueblo(), mentes.de(vecino), suyo).trato()) + azar.nextDouble() * 3));
        pueden.sort(Comparator.comparingDouble(ganas::get));
        pueden.stream().limit(cuantos).forEach(vecino -> PENDIENTES.add(new Pendiente(
                servidor.getTickCount() + azar.nextIntBetweenInclusive(LO_MENOS, LO_MAS), entrada.id(), autor(vecino).quien())));
    }

    /** Mientras menos, más ganas tiene de contestarle. */
    private static int cercania(Trato trato) {
        return switch (trato) {
            case AMIGO, AGRADECIDO -> 0;
            case CONOCIDO -> 2;
            case OFENDIDO -> 3;
            case DESCONOCIDO -> 4;
            case ASUSTADO -> 9;
        };
    }

    private static void contestar(MinecraftServer servidor, Poblacion poblacion) {
        for (Pendiente una : List.copyOf(PENDIENTES)) {
            if (servidor.getTickCount() < una.cuando) {
                continue;
            }
            PENDIENTES.remove(una);
            Vecino vecino = poblacion.vecino(Personas.id(una.persona));
            Muro.Entrada entrada = Almacen.de(servidor).muro().una(una.publicacion);
            if (vecino == null || entrada == null || vecino.falta() || poblacion.mentes().de(vecino) == null
                    || !autor(vecino).quien().equals(una.persona)) {
                continue;
            }
            if (duerme(vecino)) {
                PENDIENTES.add(new Pendiente(servidor.getTickCount() + DORMIDO, una.publicacion, una.persona));
            } else {
                contestar(servidor, vecino, entrada);
            }
        }
    }

    /** Reacciona y, casi siempre, escribe algo. Si quien publicó no está conectado, solo reacciona. */
    public static void contestar(MinecraftServer servidor, Vecino vecino, Muro.Entrada entrada) {
        Mentes mentes = vecino.poblacion().mentes();
        Trato trato = new Interior(mentes.pueblo(), mentes.de(vecino), entrada.autor().quien()).trato();
        RedSocial.Reaccion siente = switch (trato) {
            case AMIGO, AGRADECIDO -> RedSocial.Reaccion.ME_ENCANTA;
            case CONOCIDO, DESCONOCIDO -> RedSocial.Reaccion.ME_GUSTA;
            case OFENDIDO -> RedSocial.Reaccion.ENOJO;
            case ASUSTADO -> null;
        };
        if (siente != null) {
            Publicador.reaccionar(servidor, entrada, autor(vecino), siente.ordinal());
        }
        String texto = trato == Trato.ASUSTADO || servidor.overworld().random.nextInt(SOLO_REACCIONA) == 0 ? null : loQueDice(servidor, vecino, entrada);
        if (texto != null) {
            Publicador.comentar(servidor, entrada, autor(vecino), texto);
        }
    }

    /** Null si no tiene nada que decir. */
    public static String loQueDice(MinecraftServer servidor, Vecino vecino, Muro.Entrada entrada) {
        String trae = entrada.adjunto().esVideo() ? "video" : entrada.adjunto().hay() ? "foto" : "texto";
        if (!entrada.autor().esVecino()) {
            ServerPlayer jugador = servidor.getPlayerList().getPlayer(entrada.autor().uuid());
            return jugador == null ? null : Decires.comenta(jugador, vecino, trae);
        }
        Vecino otro = vecino.poblacion().vecino(Personas.id(entrada.autor().quien()));
        List<ServerPlayer> jugadores = servidor.getPlayerList().getPlayers();
        return otro == null || jugadores.isEmpty() || vecino.poblacion().mentes().de(otro) == null ? null
                : Decires.responde(jugadores.getFirst(), vecino, otro);
    }

    public static void olvidarTodo() {
        PENDIENTES.clear();
        hora = -1;
    }
}
