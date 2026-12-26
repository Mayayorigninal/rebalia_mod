package rebalia.mod.datos;

import java.text.Normalizer;
import java.util.Locale;
import java.util.function.Predicate;

/** Cómo se llama el archivo de algo que se creó con el editor. */
public final class Nombres {
    private Nombres() {
    }

    /** «Marta Olmo» da «marta_olmo», o «marta_olmo_2» si ese ya se usa. */
    public static String id(String nombre, Predicate<String> yaSeUsa) {
        String id = Normalizer.normalize(nombre, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
        id = id.isEmpty() ? "npc" : id.substring(0, Math.min(id.length(), 40));
        String libre = id;
        for (int i = 2; yaSeUsa.test(libre); i++) {
            libre = id + "_" + i;
        }
        return libre;
    }
}
