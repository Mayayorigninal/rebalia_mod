package rebalia.mod.datos;

import java.util.Map;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.apariencia.LectorDeApariencia;

/** Cómo se vería el NPC de un archivo que aún no se guarda. */
public final class VistaPrevia {
    private VistaPrevia() {
    }

    /** Lo que esté mal escrito se ignora: aquí solo importa que se vea algo. */
    public static Apariencia de(String archivo, Hoja hoja, Catalogo catalogo) {
        Nodo suya = hoja.nodo("apariencia");
        String id = hoja.texto("id");
        var campos = new Campos(archivo, suya == null || !suya.esMapa() ? new Nodo(Map.of(), 0) : suya, problema -> { });
        return LectorDeApariencia.leer(catalogo, campos, id.isEmpty() ? Carpeta.nombreCorto(archivo) : id,
                hoja.texto("agenda"));
    }
}
