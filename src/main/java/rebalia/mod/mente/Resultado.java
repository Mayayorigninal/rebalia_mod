package rebalia.mod.mente;

import java.util.Locale;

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
     */
    public record Platica(Resultado como, String chisme) {
    }
}
