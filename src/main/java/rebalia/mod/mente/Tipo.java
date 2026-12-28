package rebalia.mod.mente;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Qué tanta mente tiene un NPC. */
public enum Tipo {
    /** Sin mente: hace lo suyo, siempre atiende y siempre reacciona igual. */
    PROPOSITO,
    /** Con mente, pero no deja su puesto ni cambia su día. */
    ENFOCADO,
    /** Con mente completa. */
    ALDEANO;

    public String nombre() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean tieneMente() {
        return this != PROPOSITO;
    }

    public static List<String> nombres() {
        return Arrays.stream(values()).map(Tipo::nombre).toList();
    }

    static Tipo conNombre(String nombre) {
        return Arrays.stream(values()).filter(uno -> uno.nombre().equals(nombre)).findFirst().orElse(null);
    }
}
