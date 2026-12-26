package rebalia.mod.dinero;

import java.util.UUID;

/**
 * Dinero que va de una persona a otra.
 *
 * @param de     quién lo manda, o {@link #DEL_SERVIDOR}
 * @param numero siempre mayor que el del giro anterior de esa persona. Con los dos se reconoce uno ya cobrado
 * @param quien  el nombre de quien lo manda, para que se lea
 */
public record Giro(UUID de, long numero, UUID para, String quien, long cantidad) {
    /** Lo que da un comando a alguien que no está conectado. */
    public static final UUID DEL_SERVIDOR = new UUID(0, 0);

    boolean esElMismo(Giro otro) {
        return numero == otro.numero && de.equals(otro.de);
    }
}
