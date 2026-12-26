package rebalia.mod.datos;

import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.apariencia.LectorDeApariencia;

/** Una apariencia de apariencias/, para volver a usarla en otro NPC. Se copia: cambiarla después no cambia a quien ya la usa. */
public record Guardada(String id, String archivo, String nombre, Apariencia apariencia) {
    static Guardada leer(String archivo, Campos campos, Catalogo catalogo) {
        String id = Carpeta.nombreCorto(archivo);
        String nombre = campos.texto("nombre", id.replace('_', ' '));
        Campos suya = campos.dentro("apariencia");
        if (suya == null) {
            campos.error(campos.linea(), "falta «apariencia», con los mismos campos que en un NPC");
        }
        campos.cerrar();
        return suya == null ? null : new Guardada(id, archivo, nombre, LectorDeApariencia.leer(catalogo, suya, id, null));
    }
}
