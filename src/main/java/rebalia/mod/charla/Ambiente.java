package rebalia.mod.charla;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;
import rebalia.mod.datos.Actividad;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Correcciones;
import rebalia.mod.dialogo.Dichas;
import rebalia.mod.dialogo.LoQueDicen;
import rebalia.mod.dialogo.Origen;
import rebalia.mod.dialogo.Repertorio;
import rebalia.mod.dialogo.Suceso;
import rebalia.mod.dialogo.Trozo;
import rebalia.mod.entidad.Animo;
import rebalia.mod.entidad.NpcEntity;
import rebalia.mod.mente.Resultado;
import rebalia.mod.poblacion.Consumo;
import rebalia.mod.poblacion.Poblacion;
import rebalia.mod.poblacion.Vecino;

/**
 * Lo que los NPCs dicen sin que nadie les hable. Dos veces por segundo busca, cerca de cada jugador, a quien le toca
 * decir algo: un saludo, una frase o una charla con otro vecino. Solo el servidor sabe qué frases hay, para que nadie
 * lea en sus archivos las que todavía no le tocan. Los gestos los hace cada computadora por su cuenta.
 */
public final class Ambiente {
    static final int CADA = 10;
    /** A cuántos bloques se saluda. Más lejos hay que gritar. */
    private static final double SALUDA = 5;
    /** Quien está más a su espalda que esto no se ve, en grados. */
    private static final float VE_DE_LADO = 100;
    /** Hasta dónde se mandan las frases. Los globos no se leen de más lejos. */
    private static final double SE_LEE = 24;
    private static final double JUNTOS = 3.5;
    /** Ticks que alguien tarda en repetir algo suyo, y en decir algo que acaba de decir otro. */
    private static final int REPITE = 20 * 60 * 10;
    private static final int REPITE_OTRO = 20 * 60;
    /** Ticks antes de que el mismo vuelva a gritar, y entre un grito y otro alrededor de un jugador. */
    private static final int ENTRE_SUSTOS = 20 * 5;
    private static final int ENTRE_GRITOS = 15;

    /** Lo que se recuerda de un NPC mientras el servidor está abierto. */
    private static final class Estado {
        final Dichas dichas = new Dichas(REPITE);
        final Map<UUID, Long> saludados = new HashMap<>();
        long vuelveAHablar;
        long ocupadoHasta;
        long vuelveAGritar;
    }

    private final Poblacion poblacion;
    private final Charlas charlas;
    private final RandomSource azar = RandomSource.create();
    private final Map<Vecino, Estado> estados = new WeakHashMap<>();
    private final Map<UUID, Long> silencio = new HashMap<>();
    private final Map<UUID, Long> gritos = new HashMap<>();
    private final Dichas dichasPorAlguien = new Dichas(REPITE_OTRO);
    private final List<EntreVecinos> platicas = new ArrayList<>();
    private long ahora;

    public Ambiente(Poblacion poblacion, Charlas charlas) {
        this.poblacion = poblacion;
        this.charlas = charlas;
    }

    public void tick() {
        ahora++;
        // A media vuelta de Poblacion, para no juntar los dos trabajos en el mismo tick.
        if (ahora % CADA != CADA / 2) {
            return;
        }
        long antes = System.nanoTime();
        for (Iterator<EntreVecinos> todas = platicas.iterator(); todas.hasNext(); ) {
            EntreVecinos platica = todas.next();
            if (!platica.sigue(this)) {
                platica.vecinos().forEach(uno -> estado(uno).ocupadoHasta = 0);
                todas.remove();
            }
        }
        MinecraftServer servidor = poblacion.servidor();
        silencio.values().removeIf(hasta -> hasta < ahora);
        gritos.values().removeIf(hasta -> hasta < ahora);
        for (ServerPlayer jugador : servidor.getPlayerList().getPlayers()) {
            if (jugador.isAlive() && !jugador.isSpectator() && !silencio.containsKey(jugador.getUUID())
                    && !charlas.estaHablando(jugador) && !RebaliaMod.mercado().estaAtendiendo(jugador)) {
                alrededorDe(jugador);
            }
        }
        poblacion.consumo().sumar(Consumo.Parte.HABLAR, System.nanoTime() - antes);
    }

    private void alrededorDe(ServerPlayer jugador) {
        double distancia = Ajustes.DISTANCIA_DE_FRASES.get();
        // Habla quien lleva más tiempo esperando su turno, para que en un grupo hablen todos.
        Vecino leToca = null;
        for (Vecino vecino : poblacion.vecinos()) {
            NpcEntity cuerpo = vecino.cuerpo();
            if (cuerpo == null || cuerpo.level() != jugador.level() || vecino.ficha().repertorios().isEmpty()) {
                continue;
            }
            double cuadrado = cuerpo.distanceToSqr(jugador);
            if (cuadrado > distancia * distancia || !estaLibre(vecino)) {
                continue;
            }
            Estado estado = estado(vecino);
            if (cuadrado <= SALUDA * SALUDA && saludar(vecino, estado, jugador)) {
                return;
            }
            if (estado.vuelveAHablar <= ahora && (leToca == null || estado.vuelveAHablar < estado(leToca).vuelveAHablar)) {
                leToca = vecino;
            }
        }
        if (leToca != null) {
            decirAlgo(leToca, estado(leToca), jugador);
        }
    }

    private Estado estado(Vecino vecino) {
        return estados.computeIfAbsent(vecino, nuevo -> {
            var estado = new Estado();
            // Quien acaba de aparecer no llega hablando.
            estado.vuelveAHablar = ahora + 40 + azar.nextInt(pausa() / 2 + 1);
            return estado;
        });
    }

    private static int pausa() {
        return Ajustes.PAUSA_ENTRE_FRASES.get() * 20;
    }

    boolean estaLibre(Vecino vecino) {
        return estaDespierto(vecino) && vecino.cuerpo().animo() == Animo.TRANQUILO && vecino.oyente() == null && estado(vecino).ocupadoHasta <= ahora;
    }

    static boolean estaDespierto(Vecino vecino) {
        NpcEntity cuerpo = vecino.cuerpo();
        return cuerpo != null && cuerpo.isAlive() && cuerpo.actividad() != Actividad.DORMIR;
    }

    // ---- Saludar ----

    private boolean saludar(Vecino vecino, Estado estado, ServerPlayer jugador) {
        int cada = Ajustes.MINUTOS_ENTRE_SALUDOS.get() * 60 * 20;
        Long antes = estado.saludados.get(jugador.getUUID());
        if (cada == 0 || antes != null && ahora - antes < cada || !ve(vecino.cuerpo(), jugador)) {
            return false;
        }
        var contexto = new ContextoDelJuego(jugador, vecino);
        var frases = juntar(vecino, Repertorio::saludos);
        var frase = Dichas.elegir(frases, contexto, una -> !estado.dichas.recuerda(una.clave(), ahora)
                && !noGusta(vecino, Repertorio::saludos, una, contexto));
        if (frase == null) {
            // Un saludo repetido es mejor que hacerse el que no vio.
            frase = Dichas.elegir(frases, contexto, una -> true);
        }
        if (frase == null) {
            return false;
        }
        estado.saludados.put(jugador.getUUID(), ahora);
        List<Trozo> dice = trozos(vecino, Repertorio::saludos, frase, frase.texto(), contexto);
        decir(vecino, jugador, Red.Decir.SALUDO, frase.clave(), dice);
        Recordador.saludo(jugador, vecino, dice);
        return true;
    }

    private static boolean ve(NpcEntity cuerpo, ServerPlayer jugador) {
        float hacia = (float) (Mth.atan2(jugador.getZ() - cuerpo.getZ(), jugador.getX() - cuerpo.getX()) * Mth.RAD_TO_DEG) - 90;
        return Math.abs(Mth.wrapDegrees(hacia - cuerpo.getYRot())) < VE_DE_LADO && cuerpo.hasLineOfSight(jugador);
    }

    // ---- Sustos ----

    /** Grita algo por lo que acaba de pasar, si alguien lo puede leer y no están gritando ya los demás. */
    public void exclamar(Vecino vecino, Suceso suceso) {
        NpcEntity cuerpo = vecino.cuerpo();
        Estado estado = estado(vecino);
        if (vecino.ficha().repertorios().isEmpty() || estado.vuelveAGritar > ahora || !estaDespierto(vecino)
                || !(cuerpo.level().getNearestPlayer(cuerpo, SE_LEE) instanceof ServerPlayer jugador)
                || gritos.getOrDefault(jugador.getUUID(), 0L) > ahora) {
            return;
        }
        var contexto = new ContextoDelJuego(jugador, vecino);
        var sustos = juntar(vecino, Repertorio::sustos);
        var suyos = sustos.stream().filter(uno -> uno.por() == suceso).toList();
        var susto = Dichas.elegir(suyos, contexto, una -> !dichasPorAlguien.recuerda(una.clave(), ahora)
                && !noGusta(vecino, Repertorio::sustos, una, contexto));
        if (susto == null) {
            susto = Dichas.elegir(sustos.stream().filter(uno -> uno.por() == null).toList(), contexto, una -> true);
        }
        if (susto == null) {
            susto = Dichas.elegir(suyos, contexto, una -> true);
        }
        if (susto != null) {
            estado.vuelveAGritar = ahora + ENTRE_SUSTOS;
            gritos.put(jugador.getUUID(), ahora + ENTRE_GRITOS);
            decir(vecino, null, Red.Decir.FRASE, susto.clave(), trozos(vecino, Repertorio::sustos, susto, susto.texto(), contexto));
        }
    }

    /** Llegó otra persona en su lugar, que no ha saludado a nadie. */
    public void olvidar(Vecino vecino) {
        estados.remove(vecino);
    }

    // ---- Frases y charlas ----

    private void decirAlgo(Vecino vecino, Estado estado, ServerPlayer jugador) {
        if (pausa() == 0) {
            return;
        }
        estado.vuelveAHablar = ahora + pausa() / 2 + azar.nextInt(pausa());
        var contexto = new ContextoDelJuego(jugador, vecino);
        // Con alguien a un lado, lo natural es hablarle.
        if (platicar(vecino, estado, jugador, contexto)) {
            return;
        }
        Predicate<Repertorio.Frase> esNueva = esNueva(estado);
        var frase = Dichas.elegir(juntar(vecino, Repertorio::frases), contexto,
                una -> esNueva.test(una) && !noGusta(vecino, Repertorio::frases, una, contexto));
        if (frase != null) {
            decir(vecino, null, Red.Decir.FRASE, frase.clave(), trozos(vecino, Repertorio::frases, frase, frase.texto(), contexto));
        }
    }

    private boolean platicar(Vecino vecino, Estado estado, ServerPlayer jugador, Contexto contexto) {
        var suyas = juntar(vecino, Repertorio::charlas);
        if (suyas.isEmpty() && !vecino.ficha().alma().tipo().tieneMente() || vecino.cuerpo().caminante().vaCaminando()) {
            return false;
        }
        for (Vecino otro : poblacion.vecinos()) {
            if (otro == vecino || otro.cuerpo() == null || !puedenPlaticar(vecino, otro) || !estaLibre(otro)
                    || !vecino.cuerpo().hasLineOfSight(otro.cuerpo())) {
                continue;
            }
            var resultado = poblacion.sentidos().platicaron(vecino, otro);
            // Entre un padre y su hijo da igual quién se acercó primero.
            Vecino mayor = vecino;
            List<List<Trozo>> suya = List.of();
            if (resultado.como() == Resultado.CHISME && azar.nextInt(3) > 0) {
                suya = Decires.chisme(jugador, vecino, otro, resultado);
            } else if (resultado.como() == Resultado.NORMAL && azar.nextInt(4) > 0) {
                suya = Decires.conSuHijo(jugador, vecino, otro);
                if (suya.isEmpty()) {
                    suya = Decires.conSuHijo(jugador, otro, vecino);
                    mayor = suya.isEmpty() ? vecino : otro;
                }
            }
            if (!suya.isEmpty()) {
                empezar(mayor, mayor == vecino ? otro : vecino, Trozo.juntar(suya.getFirst()), suya.stream().<EntreVecinos.Linea>map(una -> (habla, escucha) -> una).toList());
                return true;
            }
            LoQueDicen dicen = poblacion.datos().reglas().frases();
            var lineas = dicen.platicas().get(resultado.como());
            if (lineas != null && !lineas.isEmpty()) {
                List<String> una = lineas.get(azar.nextInt(lineas.size()));
                String chisme = resultado.chisme() == null ? "" : resultado.chisme();
                empezar(vecino, otro, una.getFirst(), EntreVecinos.escritas(dicen.repertorio().archivo(), una, chisme, contexto));
                return true;
            }
            Predicate<Repertorio.Platica> esNueva = esNueva(estado);
            var platica = Dichas.elegir(suyas, contexto, una ->
                    (una.con().isEmpty() || una.con().contains(otro.ficha().id())) && esNueva.test(una));
            if (platica != null) {
                empezar(vecino, otro, platica.clave(), EntreVecinos.escritas(archivo(vecino, Repertorio::charlas, platica), platica.lineas(), "", contexto));
                return true;
            }
        }
        return false;
    }

    private void empezar(Vecino vecino, Vecino otro, String clave, List<EntreVecinos.Linea> lineas) {
        platicas.add(new EntreVecinos(vecino, otro, clave, lineas));
        estado(otro).vuelveAHablar = ahora + pausa() / 2 + azar.nextInt(pausa());
        platicas.getLast().sigue(this);
    }

    /** Los dos en su lugar, uno junto al otro y a la misma altura. */
    static boolean puedenPlaticar(Vecino uno, Vecino otro) {
        NpcEntity a = uno.cuerpo();
        NpcEntity b = otro.cuerpo();
        return a != null && b != null && a.level() == b.level() && a.distanceToSqr(b) <= JUNTOS * JUNTOS
                && Math.abs(a.getY() - b.getY()) < 1.5 && !a.caminante().vaCaminando() && !b.caminante().vaCaminando();
    }

    private <T extends Repertorio.Ocasion> Predicate<T> esNueva(Estado estado) {
        return una -> !estado.dichas.recuerda(una.clave(), ahora) && !dichasPorAlguien.recuerda(una.clave(), ahora);
    }

    private static <T> List<T> juntar(Vecino vecino, Function<Repertorio, List<T>> cuales) {
        List<Repertorio> suyos = vecino.ficha().repertorios();
        return suyos.size() == 1 ? cuales.apply(suyos.getFirst()) : suyos.stream().flatMap(uno -> cuales.apply(uno).stream()).toList();
    }

    /** En qué archivo está escrita. */
    private static <T extends Repertorio.Ocasion> String archivo(Vecino vecino, Function<Repertorio, List<T>> cuales, T una) {
        return vecino.ficha().repertorios().stream().filter(uno -> cuales.apply(uno).contains(una)).findFirst().map(Repertorio::archivo).orElse("");
    }

    /** Si alguien la marcó para rehacerla. Mientras, es mejor decir otra o callarse. */
    private static <T extends Repertorio.Ocasion> boolean noGusta(Vecino vecino, Function<Repertorio, List<T>> cuales, T una, Contexto contexto) {
        Correcciones todas = contexto.correcciones();
        return !todas.esVacia() && todas.noGusta(Origen.de(archivo(vecino, cuales, una)), una.clave());
    }

    private static <T extends Repertorio.Ocasion> List<Trozo> trozos(Vecino vecino, Function<Repertorio, List<T>> cuales, T una, String texto,
                                                                    Contexto contexto) {
        return List.of(contexto.correcciones().trozo(Origen.de(archivo(vecino, cuales, una)), texto, contexto));
    }

    // ---- Decirlo ----

    /**
     * @param aQuien a quién voltea a ver, o null si habla al aire
     * @param clave  con qué se recordará para no repetirlo, o null si no hace falta
     * @return cuántos ticks tarda en decirlo
     */
    int decir(Vecino vecino, Entity aQuien, int como, String clave, List<Trozo> trozos) {
        String texto = Trozo.juntar(trozos);
        NpcEntity cuerpo = vecino.cuerpo();
        int ticks = Mth.clamp(35 + texto.length() * 3 / 2, 50, 150);
        if (clave != null) {
            estado(vecino).dichas.anotar(clave, ahora);
            dichasPorAlguien.anotar(clave, ahora);
        }
        estado(vecino).ocupadoHasta = ahora + ticks;
        PacketDistributor.sendToPlayersNear((ServerLevel) cuerpo.level(), null, cuerpo.getX(), cuerpo.getY(), cuerpo.getZ(), SE_LEE,
                new Red.Decir(cuerpo.getId(), aQuien == null ? Red.Decir.NADIE : aQuien.getId(), como, ticks, Formato.leer(texto)));
        for (ServerPlayer jugador : ((ServerLevel) cuerpo.level()).players()) {
            if (jugador.distanceToSqr(cuerpo) <= SE_LEE * SE_LEE) {
                RebaliaMod.oidas().oir(jugador, vecino.ficha().nombre(), Oidas.AL_AIRE, 0, trozos,
                        Recordador.alAire(jugador, vecino, trozos));
            }
        }
        callarAlrededor(cuerpo, ticks + Ajustes.SILENCIO.get() * 20);
        return ticks;
    }

    /** Para que cada jugador lea una cosa a la vez, nadie más empieza a hablar junto a él hasta que pase un rato. */
    private void callarAlrededor(NpcEntity cuerpo, int ticks) {
        double distancia = Ajustes.DISTANCIA_DE_FRASES.get() + 2;
        for (ServerPlayer jugador : ((ServerLevel) cuerpo.level()).players()) {
            if (jugador.distanceToSqr(cuerpo) <= distancia * distancia) {
                silencio.merge(jugador.getUUID(), ahora + ticks, Math::max);
            }
        }
    }

    void ocupar(Vecino vecino, int ticks) {
        estado(vecino).ocupadoHasta = ahora + ticks;
    }

    boolean hayQuienOiga(NpcEntity cuerpo) {
        return cuerpo.level().hasNearbyAlivePlayer(cuerpo.getX(), cuerpo.getY(), cuerpo.getZ(), SE_LEE / 2);
    }
}
