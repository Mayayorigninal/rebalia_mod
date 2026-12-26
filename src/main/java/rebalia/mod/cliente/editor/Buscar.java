package rebalia.mod.cliente.editor;

import java.text.Normalizer;
import java.util.Locale;

/** Busca sin fijarse en acentos ni mayúsculas. */
final class Buscar {
    private Buscar() {
    }

    private static String simple(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    static boolean esIgual(String buscado, String esto) {
        return simple(buscado).strip().equals(simple(esto));
    }

    /** Si cada palabra buscada está en alguno de esos textos. */
    static boolean coincide(String buscado, String... donde) {
        String todo = simple(String.join(" ", donde));
        for (String palabra : simple(buscado).strip().split("\\s+")) {
            if (!todo.contains(palabra)) {
                return false;
            }
        }
        return true;
    }
}
