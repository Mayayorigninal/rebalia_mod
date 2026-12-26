package rebalia.mod.dialogo;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Lo que puede sobresaltar a un NPC. */
public enum Suceso {
    /** Le pegaron. */
    GOLPE,
    /** Vio un monstruo. */
    MONSTRUO,
    EXPLOSION,
    DISPARO,
    /** Le pegaron a otro. */
    PELEA,
    /** Mataron a otro. */
    MUERTE,
    /** Un diálogo lo hizo enojar, con la acción «atacar». */
    ATACAR;

    /** Como se escribe en los archivos. */
    public String nombre() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static List<String> nombres() {
        return Arrays.stream(values()).map(Suceso::nombre).toList();
    }

    static Suceso conNombre(String nombre) {
        return Arrays.stream(values()).filter(uno -> uno.nombre().equals(nombre)).findFirst().orElse(null);
    }
}
