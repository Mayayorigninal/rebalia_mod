package rebalia.mod.mente;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Cómo recibe alguien a quien le habla. Se revisan en este orden: el miedo gana al rencor, y el rencor a lo demás. */
public enum Trato {
    ASUSTADO, OFENDIDO, AGRADECIDO, AMIGO, CONOCIDO, DESCONOCIDO;

    private static final double MIEDO = 25;
    private static final double RENCOR = -12;
    private static final double AMISTAD = 45;
    private static final double SE_AGRADECE = 25;

    public String nombre() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static List<String> nombres() {
        return Arrays.stream(values()).map(Trato::nombre).toList();
    }

    static Trato de(Mente quien, String otra, Calendario calendario) {
        Lazo lazo = quien.lazo(otra, calendario);
        if (lazo.miedo() > MIEDO && lazo.miedo() > -lazo.carino() * 0.8) {
            return ASUSTADO;
        }
        if (lazo.carino() < RENCOR) {
            return OFENDIDO;
        }
        if (lazo.carino() > AMISTAD) {
            boolean agradece = quien.vivencias.stream().anyMatch(una -> otra.equals(una.quien()) && una.emocion() == Emocion.GRATITUD
                    && quien.intensidad(una, calendario) > SE_AGRADECE);
            return agradece ? AGRADECIDO : AMIGO;
        }
        return quien.lazos.containsKey(otra) || quien.dicho.containsKey(otra) ? CONOCIDO : DESCONOCIDO;
    }
}
