package rebalia.mod.mente;

import java.util.HashMap;
import java.util.Map;

/**
 * El tiempo de la mente. El del pueblo solo corre con alguien conectado: un día del juego dura 20 minutos, y si no, en una
 * noche real todos olvidarían todo. Además cada jugador lleva el suyo, para que lo que sienten por él no se enfríe
 * mientras no juega.
 */
public final class Calendario {
    public static final long DIA = 24000;
    public static final long HORA = 1000;

    private final Map<String, Long> deJugadores = new HashMap<>();
    private long pueblo;

    public Calendario() {
    }

    public Calendario(long pueblo, Map<String, Long> deJugadores) {
        this.pueblo = pueblo;
        this.deJugadores.putAll(deJugadores);
    }

    /** Pasó ese tiempo con esos jugadores conectados. */
    public void avanzar(long ticks, Iterable<String> jugadores) {
        pueblo += ticks;
        jugadores.forEach(uno -> deJugadores.merge(uno, ticks, Long::sum));
    }

    public long ahora() {
        return pueblo;
    }

    /** La fecha que cuenta para lo que se siente por esa persona. */
    public long de(String persona) {
        return persona != null && Personas.esJugador(persona) ? deJugadores.getOrDefault(persona, 0L) : pueblo;
    }

    public Map<String, Long> deJugadores() {
        return Map.copyOf(deJugadores);
    }
}
