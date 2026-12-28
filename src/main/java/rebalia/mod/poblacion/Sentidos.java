package rebalia.mod.poblacion;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import rebalia.mod.Ajustes;
import rebalia.mod.charla.Recordador;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Posicion;
import rebalia.mod.entidad.NpcEntity;
import rebalia.mod.entidad.Semblante;
import rebalia.mod.mente.Calendario;
import rebalia.mod.mente.Cambio;
import rebalia.mod.mente.Comunidad;
import rebalia.mod.mente.Mente;
import rebalia.mod.mente.Necesidad;
import rebalia.mod.mente.Personas;
import rebalia.mod.mente.Resultado;

/**
 * Une la mente con el mundo: lleva su calendario, junta a quienes están en el mismo lugar para que se hablen, aunque nadie
 * los vea, y cuenta lo que pasa. Trabaja una vez por hora del juego; lo demás se calcula cuando alguien lo pregunta.
 */
public final class Sentidos {
    /** A cuántos bloques se platica sin gritar. */
    private static final double JUNTOS = 5;
    /** Desde dónde se nota lo que le pasa a otro. */
    private static final double SE_VE = 16;
    /** Ticks entre una mirada y otra a cómo se siente cada quien. */
    private static final int CADA_ROSTRO = 20;

    private record Lugar(String persona, String mundo, double x, double y, double z, String punto) {
    }

    private final Poblacion poblacion;
    private final Mentes mentes;
    private final Quehaceres quehaceres;
    /** Quienes ya platicaron de verdad en esta hora, frente a un jugador. */
    private final Set<String> yaPlaticaron = new HashSet<>();
    private long antes = -1;
    private int ticks;

    Sentidos(Poblacion poblacion, Mentes mentes) {
        this.poblacion = poblacion;
        this.mentes = mentes;
        this.quehaceres = new Quehaceres(poblacion);
    }

    private Comunidad pueblo() {
        return mentes.pueblo();
    }

    public void tick() {
        long inicio = System.nanoTime();
        pueblo().ver(persona -> {
            Vecino vecino = poblacion.vecino(Personas.id(persona));
            return vecino == null ? List.of() : testigos(vecino);
        });
        long ahora = Poblacion.hora(poblacion.servidor().overworld());
        // Al dormir pasan muchas horas de golpe, pero nunca más de un día. Hacia atrás no se vive nada.
        long pasaron = antes < 0 ? 0 : Math.max(0, Math.min(Calendario.DIA, ahora - antes));
        antes = ahora;
        List<ServerPlayer> jugadores = poblacion.servidor().getPlayerList().getPlayers();
        if (pasaron > 0 && !jugadores.isEmpty() && !pueblo().mentes().isEmpty()) {
            vivir(pasaron, jugadores.stream().map(uno -> Personas.jugador(uno.getUUID())).toList());
        }
        if (++ticks % CADA_ROSTRO == 0) {
            poblacion.vecinos().forEach(this::rostro);
        }
        poblacion.consumo().sumar(Consumo.Parte.MENTE, System.nanoTime() - inicio);
    }

    /** La computadora de cada jugador solo sabe la emoción, no por qué. */
    private void rostro(Vecino vecino) {
        Mente suya = vecino.cuerpo() == null ? null : mentes.de(vecino);
        if (suya != null) {
            vecino.cuerpo().ponerSemblante(Semblante.de(suya, pueblo().calendario()));
        }
    }

    private void vivir(long pasaron, List<String> jugadores) {
        Calendario calendario = pueblo().calendario();
        long hora = calendario.ahora() / Calendario.HORA;
        long dia = calendario.ahora() / Calendario.DIA;
        calendario.avanzar(pasaron, jugadores);
        if (calendario.ahora() / Calendario.HORA != hora) {
            encontrarse();
            decidir();
            mentes.setDirty();
        }
        if (calendario.ahora() / Calendario.DIA != dia) {
            morirDePena(pueblo().amanece());
        }
    }

    private void morirDePena(String persona) {
        Vecino vecino = persona == null ? null : poblacion.vecino(Personas.id(persona));
        if (vecino != null && !vecino.falta()) {
            poblacion.difuntos().anotar(vecino, Component.literal(vecino.ficha().nombre() + " murió de tristeza"));
            murio(vecino, null);
            poblacion.retirar(vecino);
        }
    }

    // ---- Encontrarse ----

    private void encontrarse() {
        List<Lugar> libres = new ArrayList<>();
        for (Vecino vecino : poblacion.vecinos()) {
            ServerLevel nivel = poblacion.nivel(vecino);
            if (nivel == null || vecino.falta() || mentes.de(vecino) == null) {
                continue;
            }
            long hora = Poblacion.hora(nivel);
            var plan = vecino.plan(hora, Poblacion.ritmo(nivel));
            var tramo = plan.tramo(hora);
            String persona = pueblo().personaDe(vecino.ficha().id());
            if (plan.yaLlego(tramo, hora) && tramo.actividad() != Actividad.DORMIR && !yaPlaticaron.contains(persona)) {
                Posicion p = vecino.dondeLeToca(hora, Poblacion.ritmo(nivel));
                libres.add(new Lugar(persona, vecino.ficha().mundo(), p.x, p.y, p.z, tramo.destino().nombre()));
            }
        }
        yaPlaticaron.clear();
        while (!libres.isEmpty()) {
            Lugar uno = libres.removeLast();
            List<String> juntos = new ArrayList<>(List.of(uno.persona));
            libres.removeIf(otro -> estanJuntos(uno, otro) && juntos.add(otro.persona));
            pasaronLaHora(uno, juntos);
            pueblo().encuentro(juntos);
        }
    }

    private void pasaronLaHora(Lugar lugar, List<String> juntos) {
        long hora = Poblacion.hora(poblacion.servidor().overworld());
        var punto = poblacion.datos().caminos().punto(lugar.punto);
        List<Necesidad> sirve = punto == null ? List.of()
                : Arrays.stream(Necesidad.values()).filter(una -> punto.sirvePara().contains(una.nombre())).toList();
        juntos.forEach(una -> pueblo().voluntad().estuvo(una, sirve, juntos.size() == 1, hora));
        pueblo().voluntad().seVieron(juntos, hora);
    }

    /** Le cambia un rato del día a alguien con mente. */
    public void mandar(Vecino vecino, Cambio que) {
        Mente suya = mentes.de(vecino);
        pueblo().voluntad().mandar(suya, que);
        vecino.decidio(suya.cambios());
        mentes.setDirty();
    }

    private void decidir() {
        if (!Ajustes.DECIDEN_SOLOS.get()) {
            return;
        }
        for (Mente una : pueblo().voluntad().decidir(quehaceres, Poblacion.hora(poblacion.servidor().overworld()))) {
            Vecino vecino = poblacion.vecino(Personas.id(una.persona()));
            if (vecino != null) {
                vecino.decidio(una.cambios());
            }
        }
    }

    private static boolean estanJuntos(Lugar a, Lugar b) {
        return a.mundo.equals(b.mundo) && Math.abs(a.x - b.x) < JUNTOS && Math.abs(a.z - b.z) < JUNTOS && Math.abs(a.y - b.y) < 3;
    }

    /** Dos que un jugador vio platicar. En esta hora ya no se cuentan como encuentro. */
    public Resultado.Platica platicaron(Vecino uno, Vecino otro) {
        String a = pueblo().personaDe(uno.ficha().id());
        String b = pueblo().personaDe(otro.ficha().id());
        if (mentes.de(uno) == null || mentes.de(otro) == null) {
            return Resultado.Platica.cualquiera();
        }
        yaPlaticaron.add(a);
        yaPlaticaron.add(b);
        mentes.setDirty();
        pueblo().voluntad().seVieron(List.of(a, b), Poblacion.hora(poblacion.servidor().overworld()));
        return pueblo().platicar(a, b);
    }

    // ---- Lo que pasa ----

    /** Con qué nombre lo recuerda la gente, o null si no es nadie, como un zombi. */
    public String persona(Entity quien) {
        if (quien instanceof ServerPlayer jugador) {
            return Personas.jugador(jugador.getUUID());
        }
        return quien instanceof NpcEntity npc && npc.vecino() != null ? pueblo().personaDe(npc.vecino().ficha().id()) : null;
    }

    /**
     * Le pasó algo a alguien y los que estaban cerca lo vieron.
     *
     * @param quien quién se lo hizo, o null
     */
    public void paso(String hecho, Entity quien, Vecino victima) {
        String persona = persona(quien);
        if (persona != null && !Personas.esJugador(persona)) {
            pueblo().conocer(persona, ((NpcEntity) quien).vecino().ficha().nombre(),
                    ((NpcEntity) quien).apariencia().mujer());
        } else if (quien instanceof ServerPlayer jugador) {
            pueblo().conocer(persona, jugador.getGameProfile().getName(), false);
        }
        pueblo().paso(hecho, persona, pueblo().personaDe(victima.ficha().id()), testigos(victima));
        String hizo = quien instanceof ServerPlayer ? pueblo().loQueHizo(hecho, pueblo().personaDe(victima.ficha().id())) : null;
        if (hizo != null) {
            Recordador.ocurrio((ServerPlayer) quien, victima, hizo);
        }
        mentes.setDirty();
    }

    private Collection<String> testigos(Vecino victima) {
        List<String> todos = new ArrayList<>();
        var cuerpo = victima.cuerpo();
        if (cuerpo == null) {
            return todos;
        }
        for (Vecino otro : poblacion.vecinos()) {
            if (otro != victima && otro.cuerpo() != null && otro.cuerpo().isAlive() && otro.cuerpo().level() == cuerpo.level()
                    && otro.cuerpo().actividad() != Actividad.DORMIR && otro.cuerpo().distanceToSqr(cuerpo) < SE_VE * SE_VE
                    && mentes.de(otro) != null && otro.cuerpo().hasLineOfSight(cuerpo)) {
                todos.add(pueblo().personaDe(otro.ficha().id()));
            }
        }
        return todos;
    }

    /** Murió. Quien lo vio lo cuenta como lo vio, y los demás se enteran ese mismo día. */
    public void murio(Vecino vecino, Entity quien) {
        String persona = pueblo().personaDe(vecino.ficha().id());
        pueblo().conocer(persona, vecino.ficha().nombre(), vecino.ficha().apariencia().mujer());
        if (persona(quien) != null) {
            paso("asesinato", quien, vecino);
        }
        pueblo().falta(persona, true);
        pueblo().seEnteranTodos("muerte", null, persona);
        mentes.setDirty();
    }

    /** Un ruido, una explosión: algo que siente cada quien que estaba cerca. */
    public void susto(Vecino vecino, Vec3 donde) {
        if (mentes.de(vecino) != null && vecino.cuerpo() != null && vecino.cuerpo().distanceToSqr(donde) < SE_VE * SE_VE) {
            pueblo().paso("susto", null, pueblo().personaDe(vecino.ficha().id()), List.of());
        }
    }
}
