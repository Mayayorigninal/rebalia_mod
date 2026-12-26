package rebalia.mod.dialogo;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * En qué va cada misión de un jugador. Se guarda en su memoria, porque lo que entrega y lo que cobra es de cada quien
 * aunque FTB Quests lleve la misión por equipo, y porque FTB Quests no deja preguntar en qué va.
 */
public final class Misiones {
    public enum Estado {
        SIN_EMPEZAR, ACTIVA, COMPLETADA;

        public String nombre() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static List<String> nombres() {
            return Arrays.stream(values()).map(Estado::nombre).toList();
        }
    }

    /** Va delante del nombre. Con la diagonal nunca es igual a un recuerdo escrito en un diálogo. */
    private static final String MISION = "mision/";
    private static final String PREMIO = "premio/";

    private Misiones() {
    }

    /** Se puede escribir con «#» o sin él, como en FTB Quests. */
    public static String sinGato(String mision) {
        return mision.startsWith("#") ? mision.substring(1) : mision;
    }

    /** El recuerdo de esa misión, o null si no la ha empezado. */
    public static Recuerdo buscar(Memoria memoria, String mision) {
        return memoria.buscar(MISION + mision);
    }

    public static Estado estado(Memoria memoria, String mision) {
        int cual = (int) memoria.valor(MISION + mision);
        return cual > 0 && cual < Estado.values().length ? Estado.values()[cual] : Estado.SIN_EMPEZAR;
    }

    /** Devuelve false si ya estaba así, y entonces conserva desde cuándo. */
    public static boolean poner(Memoria memoria, String mision, Estado nuevo, Instante ahora) {
        if (estado(memoria, mision) == nuevo) {
            return false;
        }
        if (nuevo == Estado.SIN_EMPEZAR) {
            memoria.olvidar(MISION + mision);
        } else {
            memoria.anotar(MISION + mision, nuevo.ordinal(), ahora);
        }
        return true;
    }

    /** Las que ha empezado o completado. */
    public static List<String> todas(Memoria memoria) {
        return memoria.todo().keySet().stream().filter(clave -> clave.startsWith(MISION))
                .map(clave -> clave.substring(MISION.length())).toList();
    }

    public static boolean yaCobro(Memoria memoria, String mision) {
        return memoria.buscar(PREMIO + mision) != null;
    }

    public static void anotarPremio(Memoria memoria, String mision, long cantidad, Instante ahora) {
        memoria.anotar(PREMIO + mision, cantidad, ahora);
    }
}
