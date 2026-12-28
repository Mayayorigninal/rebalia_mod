package rebalia.mod.dialogo;

/**
 * De dónde salió una frase, para poder corregirla.
 *
 * @param archivo donde está escrita, como «piezas/todos.yml»
 * @param momento el de su pieza, o "" si no es de una pieza
 * @param codigo  con el que se la conoce fuera del juego, como «T1», o ""
 */
public record Origen(String archivo, String momento, String codigo) {
    /** Una frase que se dice entera, como las de un diálogo propio. */
    public static Origen de(String archivo) {
        return new Origen(archivo, "", "");
    }

    /** Con qué se reconoce, junto con lo que dice. El código no cambia aunque la pieza pase a otro archivo. */
    String donde() {
        return !codigo.isEmpty() ? codigo : !momento.isEmpty() ? momento : archivo;
    }
}
