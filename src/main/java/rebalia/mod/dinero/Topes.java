package rebalia.mod.dinero;

import java.util.Map;
import java.util.TreeMap;

/** Cuánto le han pagado hoy los NPCs a un jugador. El día es de verdad, no del juego: dormir no lo cambia. */
public final class Topes {
    /** Como límite, que no hay ninguno. */
    public static final long SIN_TOPE = 0;

    private long dia;
    private long total;
    private final Map<String, Long> porTienda;

    public Topes() {
        this(0, 0, Map.of());
    }

    public Topes(long dia, long total, Map<String, Long> porTienda) {
        this.dia = dia;
        this.total = total;
        this.porTienda = new TreeMap<>(porTienda);
    }

    public long dia() {
        return dia;
    }

    public long total() {
        return total;
    }

    public Map<String, Long> porTienda() {
        return Map.copyOf(porTienda);
    }

    boolean estaVacio() {
        return total == 0;
    }

    /**
     * Cuánto se le puede pagar todavía hoy.
     *
     * @param quien      la tienda o el NPC que paga
     * @param topeDeEse  lo más que ese paga al día, o {@link #SIN_TOPE}
     * @param topeDeTodo lo más que pagan entre todos, o {@link #SIN_TOPE}
     */
    public long queda(String quien, long topeDeEse, long topeDeTodo, long hoy) {
        boolean esHoy = dia == hoy;
        long deEse = topeDeEse == SIN_TOPE ? Long.MAX_VALUE : topeDeEse - (esHoy ? porTienda.getOrDefault(quien, 0L) : 0);
        long deTodo = topeDeTodo == SIN_TOPE ? Long.MAX_VALUE : topeDeTodo - (esHoy ? total : 0);
        return Math.max(0, Math.min(deEse, deTodo));
    }

    public void anotar(String quien, long cantidad, long hoy) {
        if (dia != hoy) {
            dia = hoy;
            total = 0;
            porTienda.clear();
        }
        total += cantidad;
        porTienda.merge(quien, cantidad, Long::sum);
    }
}
