package rebalia.mod.dialogo;

import java.util.List;

/**
 * Un pedazo de lo que alguien dice: un saludo, lo que sabe, lo que siente. Con varios se arma una respuesta.
 *
 * @param momento  en qué parte de la plática va; es uno de {@link LectorDePiezas#MOMENTOS}
 * @param textos   varias maneras de decir lo mismo
 * @param femenino las mismas para una mujer, o vacía si no cambian
 * @param unica    si en cada pueblo solo la dice una persona
 * @param origen   de dónde salió, para poder corregirla
 * @param deTodos  si la podría decir cualquiera, sin importar cómo habla ni en qué cree
 */
public record Pieza(Origen origen, String momento, Condicion si, List<String> textos, List<String> femenino, boolean unica, boolean deTodos, int linea) {
    List<String> para(boolean mujer) {
        return mujer && !femenino.isEmpty() ? femenino : textos;
    }
}
