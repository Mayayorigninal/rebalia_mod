package rebalia.mod.rutina;

import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Ficha;
import rebalia.mod.datos.Punto;
import rebalia.mod.datos.Ruta;

/**
 * Un pedazo del día: caminar a un lugar y quedarse haciendo algo.
 *
 * @param inicio  tick del plan en que sale
 * @param llegada tick del plan en que llega
 * @param ruta    por dónde va, o null si ya estaba ahí
 * @param destino dónde se queda
 * @param paso    la parte de su agenda que está cumpliendo
 * @param orden   qué número de cosa del día es, para retomar el plan si cambia el clima
 * @param refugio si está ahí por la lluvia y no por su agenda
 */
public record Tramo(int inicio, int llegada, Ruta ruta, Punto destino, Ficha.Paso paso, int orden, boolean refugio) {
    public Actividad actividad() {
        return refugio ? Actividad.ESPERAR : paso.actividad();
    }

    /** Objeto que lleva, o null. */
    public String mano() {
        return paso.mano();
    }
}
