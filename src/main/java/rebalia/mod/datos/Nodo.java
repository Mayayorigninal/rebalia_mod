package rebalia.mod.datos;

import java.util.List;
import java.util.Map;

/**
 * Un valor de un archivo YAML junto con la línea donde está, para poder señalar los errores.
 * El contenido es un texto, una lista, un mapa o null.
 */
public record Nodo(Object contenido, int linea) {
    public boolean esTexto() {
        return contenido instanceof String;
    }

    public boolean esLista() {
        return contenido instanceof List;
    }

    public boolean esMapa() {
        return contenido instanceof Map;
    }

    public String texto() {
        return (String) contenido;
    }

    @SuppressWarnings("unchecked")
    public List<Nodo> lista() {
        return (List<Nodo>) contenido;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Nodo> mapa() {
        return (Map<String, Nodo>) contenido;
    }
}
