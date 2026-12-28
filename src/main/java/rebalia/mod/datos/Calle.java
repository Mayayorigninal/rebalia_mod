package rebalia.mod.datos;

import java.util.List;

/**
 * Varios puntos seguidos que se pueden caminar en los dos sentidos.
 *
 * @param puntos sus nombres, en orden
 * @param ancho  bloques de orilla a orilla, o 0 si no se sabe y conviene ir por el centro
 * @param linea  dónde está escrita, para avisar
 */
public record Calle(List<String> puntos, double ancho, int linea) {
    /** Más de esto ya no es una calle sino una plaza. */
    public static final double ANCHO_MAXIMO = 32;
}
