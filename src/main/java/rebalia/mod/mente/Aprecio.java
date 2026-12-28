package rebalia.mod.mente;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** En palabras, qué tanto quiere alguien a otro. Nadie en el juego ve el número. */
public enum Aprecio {
    ODIO(-101), RENCOR(-60), DISGUSTO(-25), NEUTRAL(-8), SIMPATIA(12), AMISTAD(40), CARINO(75);

    private final int desde;

    Aprecio(int desde) {
        this.desde = desde;
    }

    /** Desde qué número, de -100 a 100. */
    public int desde() {
        return desde;
    }

    public static Aprecio de(double cuanto) {
        Aprecio cual = ODIO;
        for (Aprecio uno : values()) {
            if (cuanto >= uno.desde) {
                cual = uno;
            }
        }
        return cual;
    }

    /** Si es eso o todavía más: con «amistad» también sirve el cariño, y con «rencor», el odio. */
    public boolean incluye(Aprecio otro) {
        return this == NEUTRAL ? otro == this : ordinal() > NEUTRAL.ordinal() ? otro.ordinal() >= ordinal() : otro.ordinal() <= ordinal();
    }

    public String nombre() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static List<String> nombres() {
        return Arrays.stream(values()).map(Aprecio::nombre).toList();
    }

    public static Aprecio conNombre(String nombre) {
        return Arrays.stream(values()).filter(uno -> uno.nombre().equals(nombre)).findFirst().orElse(null);
    }
}
