package rebalia.mod.poblacion;

import java.util.ArrayDeque;
import java.util.Queue;
import rebalia.mod.entidad.Caminante;

/**
 * Buscar un camino entre los bloques es lo más caro que hace un NPC. Aquí hacen fila, y cada tick
 * se atiende solo a unos cuantos.
 */
public final class ColaDeRutas {
    private final Queue<Caminante> fila = new ArrayDeque<>();

    public void pedir(Caminante caminante) {
        fila.add(caminante);
    }

    void atender(int cuantas) {
        for (int i = 0; i < cuantas && !fila.isEmpty(); i++) {
            Caminante siguiente = fila.remove();
            if (!siguiente.buscarRodeo()) {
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
