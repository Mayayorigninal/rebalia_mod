package rebalia.mod.mente;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Lo que distingue el carácter de alguien. Cada uno va de 0 a 100, y 50 es lo normal. El orden no debe cambiar: se guarda. */
public enum Rasgo {
    SOCIABLE("le encanta platicar", "es de pocas palabras"),
    GENIO("tiene mal genio", "tiene mucha paciencia"),
    NERVIOS("se preocupa por todo", "tiene nervios de acero"),
    VALOR("no le teme a nada", "se asusta con facilidad"),
    BONDAD("tiene buen corazón", "solo piensa en lo suyo"),
    ORGULLO("tiene mucho orgullo", "no presume de nada"),
    CODICIA("le gusta mucho el dinero", "no le interesa el dinero"),
    TEMPLE("aguanta lo que sea", "todo le afecta"),
    HONRADEZ("nunca miente", "le echa de más a lo que cuenta");

    /** De aquí para arriba se le nota, y de aquí para abajo también. */
    static final int ALTO = 70;
    static final int BAJO = 30;

    private final String siAlto;
    private final String siBajo;

    Rasgo(String siAlto, String siBajo) {
        this.siAlto = siAlto;
        this.siBajo = siBajo;
    }

    /** Como se escribe en los archivos. */
    public String nombre() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Cómo lo cuenta la gente, si se le nota. */
    String frase(boolean alto) {
        return alto ? siAlto : siBajo;
    }

    public static List<String> nombres() {
        return Arrays.stream(values()).map(Rasgo::nombre).toList();
    }

    public static Rasgo conNombre(String nombre) {
        return Arrays.stream(values()).filter(uno -> uno.nombre().equals(nombre)).findFirst().orElse(null);
    }
}
