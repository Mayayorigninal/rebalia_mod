package rebalia.mod.mente;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Lo que distingue el carácter de alguien. Cada uno va de 0 a 100, y 50 es lo normal. El orden no debe cambiar: se guarda. */
public enum Rasgo {
    SOCIABLE("le encanta platicar", "es de pocas palabras", "platicador|platicadora", "callad{o}"),
    GENIO("tiene mal genio", "tiene mucha paciencia", "enojón|enojona", "paciente"),
    NERVIOS("se preocupa por todo", "tiene nervios de acero", "nervios{o}", "seren{o}"),
    VALOR("no le teme a nada", "se asusta con facilidad", "valiente", "miedos{o}"),
    BONDAD("tiene buen corazón", "solo piensa en lo suyo", "bondados{o}", "egoísta"),
    ORGULLO("tiene mucho orgullo", "no presume de nada", "orgullos{o}", "humilde"),
    CODICIA("le gusta mucho el dinero", "no le interesa el dinero", "codicios{o}", "desprendid{o}"),
    TEMPLE("aguanta lo que sea", "todo le afecta", "resistente", "sensible"),
    HONRADEZ("nunca miente", "le echa de más a lo que cuenta", "honest{o}", "exagerad{o}");

    /** De aquí para arriba se le nota, y de aquí para abajo también. */
    static final int ALTO = 70;
    static final int BAJO = 30;

    private final String siAlto;
    private final String siBajo;

    /** Lo mismo en una palabra. «el|ella» cuando no basta con {o}. */
    private final String altoEnCorto;
    private final String bajoEnCorto;

    Rasgo(String siAlto, String siBajo, String altoEnCorto, String bajoEnCorto) {
        this.siAlto = siAlto;
        this.siBajo = siBajo;
        this.altoEnCorto = altoEnCorto;
        this.bajoEnCorto = bajoEnCorto;
    }

    /** Como se escribe en los archivos. */
    public String nombre() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Cómo lo cuenta la gente, si se le nota. */
    String frase(boolean alto) {
        return alto ? siAlto : siBajo;
    }

    /** «valiente», para una etiqueta. */
    String palabra(boolean alto, boolean mujer) {
        String[] suyas = Perfil.conGenero(alto ? altoEnCorto : bajoEnCorto, mujer).split("\\|");
        return suyas[mujer ? suyas.length - 1 : 0];
    }

    public static List<String> nombres() {
        return Arrays.stream(values()).map(Rasgo::nombre).toList();
    }

    public static Rasgo conNombre(String nombre) {
        return Arrays.stream(values()).filter(uno -> uno.nombre().equals(nombre)).findFirst().orElse(null);
    }
}
