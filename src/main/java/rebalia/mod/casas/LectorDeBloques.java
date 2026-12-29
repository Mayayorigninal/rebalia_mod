package rebalia.mod.casas;

import java.util.Map;
import java.util.TreeMap;
import rebalia.mod.datos.Campos;
import rebalia.mod.datos.Parecidos;

/** Lee un archivo de bloques/: para qué sirve cada bloque de otro mod, como «otro_mod:silla: asiento». */
public final class LectorDeBloques {
    public static final String CARPETA = "bloques";

    private LectorDeBloques() {
    }

    public static Map<String, Mueble> leer(Campos campos) {
        Map<String, Mueble> ensenados = new TreeMap<>();
        for (String bloque : campos.nombres()) {
            String nombre = campos.texto(bloque, "");
            Mueble mueble = Mueble.conNombre(nombre);
            if (!bloque.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
                campos.error(campos.linea(bloque), "«" + bloque + "» no es el nombre de un bloque. Se escribe entre comillas, como «\"otro_mod:silla\": asiento»");
            } else if (mueble == null) {
                campos.error(campos.linea(bloque), "no sé qué es «" + nombre + "»" + Parecidos.pista(nombre, Mueble.nombres())
                        + ". Puede ser: " + String.join(", ", Mueble.nombres()));
            } else {
                ensenados.put(bloque, mueble);
            }
        }
        return ensenados;
    }
}
