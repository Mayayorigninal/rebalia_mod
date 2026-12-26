package rebalia.mod.cliente.editor;

import java.util.Arrays;
import java.util.function.Consumer;
import rebalia.mod.datos.Hoja;

/** Una de las pestañas del editor. Lee y cambia el archivo por medio de su {@link Hoja}. */
abstract class Pestana {
    final Editor editor;

    Pestana(Editor editor) {
        this.editor = editor;
    }

    abstract String nombre();

    abstract void llenar(Panel panel);

    /** Si en vez del NPC lleva su propia columna a la izquierda. */
    boolean conColumna() {
        return false;
    }

    void llenarColumna(Panel columna) {
    }

    /** Si conviene ver la cara de cerca. */
    boolean miraLaCara() {
        return false;
    }

    /** Si sirve aunque el archivo esté mal escrito. */
    boolean sirveMalEscrito() {
        return false;
    }

    Hoja hoja() {
        return editor.documento().hoja();
    }

    /** Un cambio que se ve en el mismo campo donde se escribe. */
    void escribir(String texto, Object... ruta) {
        editor.cambiar(String.join("/", Arrays.stream(ruta).map(Object::toString).toList()), hoja -> {
            if (texto.isBlank()) {
                hoja.quitar(ruta);
            } else {
                hoja.escribir(texto, ruta);
            }
        });
    }

    /** Un cambio que agrega o quita cosas de la pestaña. */
    void cambiar(Consumer<Hoja> cambio) {
        editor.cambiar("", cambio);
        editor.rearmar();
    }

    /** Si ese campo dice que sí, de cualquiera de las formas que entiende el servidor. */
    boolean diceQueSi(Object... ruta) {
        return hoja().texto(ruta).matches("(?i)sí|si|true");
    }

    /** Escribe lo que se escogió en una lista, o quita el campo si se escogió nada. */
    void poner(String elegido, Object... ruta) {
        escribir(elegido, ruta);
        editor.rearmar();
    }

    static Object[] mas(Object[] ruta, Object... otras) {
        Object[] toda = Arrays.copyOf(ruta, ruta.length + otras.length);
        System.arraycopy(otras, 0, toda, ruta.length, otras.length);
        return toda;
    }
}
