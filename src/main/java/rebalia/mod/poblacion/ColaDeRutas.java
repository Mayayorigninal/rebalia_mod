package rebalia.mod.poblacion;

import java.util.ArrayDeque;
import java.util.Queue;

/**
 * Buscar un camino entre los bloques es lo más caro que hace un NPC. Aquí hacen fila, y cada tick
 * se atiende solo a unos cuantos.
 */
public final class ColaDeRutas {
    /** Quien espera su turno. Devuelve false si ya no hacía falta buscar. */
    public interface Pedido {
        boolean buscar();
    }

    private final Queue<Pedido> fila = new ArrayDeque<>();

    public void pedir(Pedido pedido) {
        fila.add(pedido);
    }

    void atender(int cuantas) {
        for (int i = 0; i < cuantas && !fila.isEmpty(); i++) {
            Pedido siguiente = fila.remove();
            if (!siguiente.buscar()) {
                // Ya no la necesitaba: su lugar es para el siguiente.
                i--;
            }
        }
    }

    public int esperando() {
        return fila.size();
    }

    void vaciar() {
        fila.clear();
    }
}
