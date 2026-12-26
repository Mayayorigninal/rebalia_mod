package rebalia.mod.apariencia;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** La forma de caminar de alguien. El orden no debe cambiar: viaja por la red como número. */
public enum Andar {
    NORMAL(1, 0, 0, 0, 1, 1, 0),
    /** Despacio, encorvado y casi sin levantar los pies. */
    ANCIANO(0.62, 20, -12, 0, 0.35f, 0.75f, 12),
    /** A brincos, como los niños. */
    SALTARIN(1.08, 0, -4, 0.16f, 1.5f, 1.15f, 10),
    /** Derecho, con pasos de marcha. */
    FIRME(1, -4, 4, 0, 1.35f, 1.1f, 0),
    /** Arrastra los pies y ve al suelo. */
    CANSADO(0.75, 9, 14, 0, 0.45f, 0.8f, 6),
    /** Casi corre, echado hacia adelante. */
    APURADO(1.4, 9, -6, 0.03f, 1.1f, 1.1f, 60);

    private static final Andar[] TODAS = values();

    /** Cuánto cambia su paso, si su archivo no dice una velocidad. */
    public final double rapidez;
    /** Grados que se dobla hacia adelante desde la cadera, también cuando está quieto. */
    public final float inclinacion;
    /** Grados que baja la cabeza. Con un número negativo la levanta, por ejemplo para ver al frente aunque vaya encorvado. */
    public final float cabeza;
    /** Bloques que se despega del suelo en cada paso. */
    public final float brinco;
    /** Cuánto mueve los brazos, contra lo normal. */
    public final float brazos;
    public final float piernas;
    /** Grados que lleva doblados los codos al caminar, de más. */
    public final float codos;

    Andar(double rapidez, float inclinacion, float cabeza, float brinco, float brazos, float piernas, float codos) {
        this.rapidez = rapidez;
        this.inclinacion = inclinacion;
        this.cabeza = cabeza;
        this.brinco = brinco;
        this.brazos = brazos;
        this.piernas = piernas;
        this.codos = codos;
    }

    /** Como se escribe en los archivos. */
    public String nombre() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Andar conNombre(String nombre) {
        return Arrays.stream(TODAS).filter(una -> una.nombre().equals(nombre)).findFirst().orElse(null);
    }

    public static Andar conNumero(int numero) {
        return numero >= 0 && numero < TODAS.length ? TODAS[numero] : NORMAL;
    }

    public static List<String> nombres() {
        return Arrays.stream(TODAS).map(Andar::nombre).toList();
    }

    /** Si nadie la escogió: los niños brincan y los guardias marchan. */
    static Andar porSuCuerpo(double estatura, String ropa) {
        return estatura <= 0.75 ? SALTARIN : ropa.contains("/guardia/") ? FIRME : NORMAL;
    }
}
