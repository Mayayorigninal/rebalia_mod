package rebalia.mod.rutina;

import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Punto;
import rebalia.mod.datos.Ruta;

/**
 * Un pedazo del día: caminar a un lugar y quedarse haciendo algo.
 *
 * @param inicio  tick del plan en que sale
 * @param llegada tick del plan en que llega
 * @param ruta    por dónde va, o null si ya estaba ahí
 * @param destino dónde se queda
 * @param mano    objeto que lleva, o null
 */
public record Tramo(int inicio, int llegada, Ruta ruta, Punto destino, Actividad actividad, String mano) {
}
