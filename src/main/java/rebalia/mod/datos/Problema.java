package rebalia.mod.datos;

/**
 * Algo mal escrito en un archivo.
 *
 * @param linea empieza en 1; 0 significa que es de todo el archivo
 * @param grave si es false, es solo un aviso y el archivo se carga igual
 */
public record Problema(String archivo, int linea, String mensaje, boolean grave) {
    public Problema(String archivo, int linea, String mensaje) {
        this(archivo, linea, mensaje, true);
    }

    @Override
    public String toString() {
        return (grave ? "" : "Aviso: ") + archivo + (linea > 0 ? ", línea " + linea : "") + ": " + mensaje;
    }
}
