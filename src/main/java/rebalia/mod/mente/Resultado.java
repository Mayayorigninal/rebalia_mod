package rebalia.mod.mente;

import java.util.Locale;
import java.util.Map;

/** Cómo salió una plática entre dos vecinos. */
public enum Resultado {
    /** Hablaron de cualquier cosa. */
    NORMAL,
    PLEITO, BUEN_RATO, CONSUELO, CHISME;

    public String nombre() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * @param chisme lo que uno le contó al otro, o null
     * @param cuenta lo que sabe quien lo cuenta, para escoger sus frases; vacío si eso no se cuenta con las de siempre
     * @param oye    cómo lo toma el otro
     */
    public record Platica(Resultado como, String chisme, Map<String, String> cuenta, Map<String, String> oye) {
        Platica(Resultado como) {
            this(como, null, Map.of(), Map.of());
        }

        public static Platica cualquiera() {
            return new Platica(NORMAL);
        }
    }
}
