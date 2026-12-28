package rebalia.mod.mente;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Lo que alguien valora. Si pasa algo que lo toca, lo siente más. */
public enum Importa {
    FAMILIA("su familia"), AMISTAD("sus amistades"), TRABAJO("su trabajo"), DINERO("el dinero"), NATURALEZA("la naturaleza"),
    ORDEN("que haya orden"), FE("su fe"), HONOR("su palabra");

    private final String frase;

    Importa(String frase) {
        this.frase = frase;
    }

    public String nombre() {
        return name().toLowerCase(Locale.ROOT);
    }

    String frase() {
        return frase;
    }

    public static List<String> nombres() {
        return Arrays.stream(values()).map(Importa::nombre).toList();
    }

    static Importa conNombre(String nombre) {
        return Arrays.stream(values()).filter(uno -> uno.nombre().equals(nombre)).findFirst().orElse(null);
    }
}
