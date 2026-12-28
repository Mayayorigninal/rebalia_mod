package rebalia.mod.rutina;

import java.util.List;
import rebalia.mod.datos.Ficha;
import rebalia.mod.datos.Hora;
import rebalia.mod.datos.Posicion;
import rebalia.mod.mente.Cambio;

/**
 * El día completo de un NPC, calculado de una vez. Con la hora basta para saber dónde está:
 * nadie tiene que moverlo mientras no lo ven.
 */
public final class Plan {
    private final int comienzo;
    private final long ciclo;
    private final double ritmo;
    private final double velocidad;
    private final Tramo[] tramos;
    private final Ficha.Jornada jornada;
    private final boolean lluvia;
    private final List<Cambio> cambios;

    /**
     * @param comienzo  hora del día en la que empieza el plan
     * @param ciclo     número de día del plan
     * @param ritmo     cuánto avanza la hora por cada tick del servidor; 1 en Minecraft normal
     * @param velocidad bloques por tick del servidor
     * @param jornada   la parte de su agenda que toca ese día
     * @param lluvia    si lo que falta del día está pensado para no mojarse
     * @param cambios   lo que decidió hacer por su cuenta
     */
    Plan(int comienzo, long ciclo, double ritmo, double velocidad, Tramo[] tramos, Ficha.Jornada jornada, boolean lluvia,
         List<Cambio> cambios) {
        this.cambios = cambios;
        this.comienzo = comienzo;
        this.ciclo = ciclo;
        this.ritmo = ritmo;
        this.velocidad = velocidad;
        this.tramos = tramos;
        this.jornada = jornada;
        this.lluvia = lluvia;
    }

    static long ciclo(long hora, int comienzo) {
        return Math.floorDiv(hora - comienzo, (long) Hora.DIA);
    }

    public boolean sirve(long hora, double ritmo) {
        return ciclo(hora, comienzo) == ciclo && ritmo == this.ritmo;
    }

    int fase(long hora) {
        return (int) Math.floorMod(hora - comienzo, (long) Hora.DIA);
    }

    /** En qué pedazo del día va a esa hora. */
    public Tramo tramo(long hora) {
        int fase = fase(hora);
        int bajo = 0;
        int alto = tramos.length - 1;
        while (bajo < alto) {
            int medio = (bajo + alto + 1) >>> 1;
            if (tramos[medio].inicio() <= fase) {
                bajo = medio;
            } else {
                alto = medio - 1;
            }
        }
        return tramos[bajo];
    }

    public boolean yaLlego(Tramo tramo, long hora) {
        return tramo.ruta() == null || fase(hora) >= tramo.llegada();
    }

    /** Bloques que lleva recorridos de la ruta de ese tramo. */
    public double avance(Tramo tramo, long hora) {
        return (fase(hora) - tramo.inicio()) / ritmo * velocidad;
    }

    /**
     * Dónde le toca estar a esa hora, sin mirar el mundo.
     *
     * @param lado qué tan a la orilla camina, de 0 a 1
     */
    public Posicion posicion(long hora, double lado, Posicion salida) {
        Tramo tramo = tramo(hora);
        if (!yaLlego(tramo, hora)) {
            double avance = avance(tramo, hora);
            return tramo.ruta().en(avance, tramo.ruta().carril(avance, lado), salida);
        }
        var destino = tramo.destino();
        float giro = Float.isNaN(destino.mira()) ? giroAlLlegar(tramo) : destino.mira();
        return salida.poner(destino.x(), destino.y(), destino.z(), giro);
    }

    public static float giroAlLlegar(Tramo tramo) {
        return tramo.ruta() == null ? 0 : tramo.ruta().en(tramo.ruta().largo(), 0, new Posicion()).giro;
    }

    /** Lo que hace hoy: su día de siempre o uno especial. */
    public Ficha.Jornada jornada() {
        return jornada;
    }

    public boolean lluvia() {
        return lluvia;
    }

    /** La misma lista con que se hizo, para saber si ya es otra. */
    public List<Cambio> cambios() {
        return cambios;
    }

    public Tramo[] tramos() {
        return tramos.clone();
    }

    public int comienzo() {
        return comienzo;
    }
}
