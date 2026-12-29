package rebalia.mod.dialogo;

import java.util.List;

/**
 * Por qué alguien dijo una frase y no otra, para poder juzgarla después.
 *
 * @param codigo   con el que se conoce la frase, o ""
 * @param momento  en qué parte de la plática va
 * @param voz      la forma de hablar para la que está escrita, o "" si la diría cualquiera
 * @param cumple   lo que pide la frase y se cumplía, como «Cómo te trata: amigo»
 * @param entre    de cuántas que venían igual de bien al caso salió por suerte; con 0, ya le había dicho todas
 */
public record Razon(String codigo, String momento, String voz, List<String> cumple, int entre) {
    /** «El saludo (T12): cómo te trata: amigo. Salió por suerte entre 6 que venían igual al caso». */
    String explicada() {
        String que = LectorDePiezas.MOMENTOS.getOrDefault(momento, momento);
        return Character.toUpperCase(que.charAt(0)) + que.substring(1) + (codigo.isEmpty() ? "" : " (" + codigo + ")") + ": "
                + (cumple.isEmpty() ? "la puede decir en cualquier caso" : String.join(", ", cumple)) + ". "
                + (entre == 0 ? "Ya te había dicho todas las que venían al caso, y repitió la más vieja" : entre == 1 ? "Era la única nueva que venía al caso"
                : "Salió por suerte entre " + entre + " que venían igual al caso");
    }
}
