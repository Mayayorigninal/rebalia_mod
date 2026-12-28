package rebalia.mod.mente;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Qué es alguien de otra persona. El orden no debe cambiar: se guarda como número. */
public enum Parentesco {
    PAREJA("esposo", "esposa"), PADRES("padre", "madre"), HIJOS("hijo", "hija"), HERMANOS("hermano", "hermana"),
    ABUELOS("abuelo", "abuela"), NIETOS("nieto", "nieta"), TIOS("tío", "tía"), SOBRINOS("sobrino", "sobrina"),
    PRIMOS("primo", "prima");

    private final String el;
    private final String ella;

    Parentesco(String el, String ella) {
        this.el = el;
        this.ella = ella;
    }

    /** «hermana», para leerse. */
    public String palabra(boolean mujer) {
        return mujer ? ella : el;
    }

    /** Qué es uno del otro, visto desde el otro lado: si ella es su madre, él es su hijo. */
    public Parentesco inverso() {
        return switch (this) {
            case PADRES -> HIJOS;
            case HIJOS -> PADRES;
            case ABUELOS -> NIETOS;
            case NIETOS -> ABUELOS;
            case TIOS -> SOBRINOS;
            case SOBRINOS -> TIOS;
            default -> this;
        };
    }

    public static List<String> palabras() {
        List<String> todas = new ArrayList<>();
        for (Parentesco uno : values()) {
            todas.add(uno.el);
            todas.add(uno.ella);
        }
        return todas;
    }

    /** Con o sin acento, o null. */
    public static Parentesco conPalabra(String escrita) {
        String limpia = escrita.strip().toLowerCase(Locale.ROOT).replace("tio", "tío").replace("tia", "tía");
        for (Parentesco uno : values()) {
            if (uno.el.equals(limpia) || uno.ella.equals(limpia)) {
                return uno;
            }
        }
        return null;
    }
}
