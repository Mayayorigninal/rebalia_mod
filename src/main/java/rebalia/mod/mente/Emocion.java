package rebalia.mod.mente;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Lo que alguien siente. El orden no debe cambiar: se guarda como número. */
public enum Emocion {
    ALEGRIA(true, 1.0, "alegría"), GRATITUD(true, 1.5, "gratitud"), ALIVIO(true, 0.5, "alivio"), TRISTEZA(false, 1.5, "tristeza"),
    MIEDO(false, 0.4, "miedo"), ENOJO(false, 0.8, "enojo"), CULPA(false, 1.0, "culpa"), SOLEDAD(false, 1.0, "soledad"),
    PENA(false, 1.0, "pena", TRISTEZA), SATISFACCION(true, 0.6, "satisfacción", ALEGRIA), DESCONFIANZA(false, 0.8, "desconfianza", MIEDO),
    INDIGNACION(false, 0.8, "indignación", ENOJO), ADMIRACION(true, 1.0, "admiración", ALEGRIA), VERGUENZA(false, 1.0, "vergüenza", CULPA),
    RESPETO(true, 1.0, "respeto", ALEGRIA), DIVERSION(true, 0.4, "diversión", ALEGRIA), SORPRESA(true, 0.4, "sorpresa", ALIVIO);

    private final boolean buena;
    private final double dias;
    private final String palabra;
    private final Emocion basica;

    /** @param dias cuántos días del juego tarda en bajar a la mitad */
    Emocion(boolean buena, double dias, String palabra) {
        this(buena, dias, palabra, null);
    }

    /** @param basica la que se le parece, para lo que solo distingue las de siempre */
    Emocion(boolean buena, double dias, String palabra, Emocion basica) {
        this.basica = basica;
        this.buena = buena;
        this.dias = dias;
        this.palabra = palabra;
    }

    public boolean esBuena() {
        return buena;
    }

    /** Si es esa, o una que se le parece: quien siente pena también está triste. */
    public boolean es(String nombre) {
        return nombre().equals(nombre) || basica != null && basica.nombre().equals(nombre);
    }

    double dias() {
        return dias;
    }

    /** Con acentos, para leerse. */
    public String palabra() {
        return palabra;
    }

    public String nombre() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static List<String> nombres() {
        return Arrays.stream(values()).map(Emocion::nombre).toList();
    }

    public static Emocion conNombre(String nombre) {
        return Arrays.stream(values()).filter(una -> una.nombre().equals(nombre)).findFirst().orElse(null);
    }
}
