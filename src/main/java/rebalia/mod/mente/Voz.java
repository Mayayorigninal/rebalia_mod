package rebalia.mod.mente;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Cómo habla alguien. Sale de su carácter si su archivo no lo dice; a quien no se le nota ninguna, habla como cualquiera. */
public enum Voz {
    COMUN, GRUNON, IRONICO, SECO, SOLEMNE, PLATICADOR, TIMIDO, NINO;

    /** Con menos que esto no se le nota. */
    private static final double SE_NOTA = 0.32;
    /** Lo que inclina a hablar como alguien solemne. */
    private static final List<String> DE_SOLEMNE = List.of("fe", "tradicion", "honor");

    /** Como se escribe en los archivos. */
    public String nombre() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Con qué tono dice las cosas. */
    public String tono() {
        return switch (this) {
            case COMUN -> "como cualquiera";
            case GRUNON -> "de mal genio";
            case IRONICO -> "con ironía";
            case SECO -> "en seco";
            case SOLEMNE -> "con solemnidad";
            case PLATICADOR -> "con muchas ganas de hablar";
            case TIMIDO -> "con timidez";
            case NINO -> "como un niño";
        };
    }

    public static List<String> nombres() {
        return Arrays.stream(values()).map(Voz::nombre).toList();
    }

    public static Voz conNombre(String nombre) {
        return Arrays.stream(values()).filter(una -> una.nombre().equals(nombre)).findFirst().orElse(null);
    }

    static Voz de(Caracter suyo) {
        Voz cual = COMUN;
        double mayor = SE_NOTA;
        for (Voz una : values()) {
            double cuanto = una.vaCon(suyo);
            if (cuanto > mayor) {
                cual = una;
                mayor = cuanto;
            }
        }
        return cual;
    }

    private double vaCon(Caracter suyo) {
        double sociable = suyo.inclina(Rasgo.SOCIABLE);
        double genio = suyo.inclina(Rasgo.GENIO);
        double bondad = suyo.inclina(Rasgo.BONDAD);
        double nervios = suyo.inclina(Rasgo.NERVIOS);
        return switch (this) {
            case COMUN, NINO -> 0;
            case GRUNON -> genio - 0.3 * bondad - 0.2 * sociable;
            case IRONICO -> 0.7 * suyo.inclina(Rasgo.ORGULLO) + 0.4 * genio + 0.2 * sociable - 0.2 * nervios;
            case SECO -> -0.9 * sociable - 0.4 * nervios + 0.2 * suyo.inclina(Rasgo.TEMPLE);
            case SOLEMNE -> 0.5 * bondad + 0.35 * DE_SOLEMNE.stream().mapToDouble(suyo::inclina).sum() - 0.2 * genio;
            case PLATICADOR -> 1.1 * sociable - 0.2 * nervios;
            case TIMIDO -> 0.8 * nervios - 0.5 * suyo.inclina(Rasgo.VALOR) - 0.3 * sociable;
        };
    }
}
