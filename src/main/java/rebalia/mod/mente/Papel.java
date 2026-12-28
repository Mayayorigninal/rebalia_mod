package rebalia.mod.mente;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Qué tuvo que ver alguien con lo que pasó. */
public enum Papel {
    VICTIMA, FAMILIA, BENEFICIADO, AUTORIDAD, ENEMIGO, TESTIGO, OIDAS;

    /** Con menos cariño que esto, no le duele lo que le pase. */
    private static final double ENEMISTAD = -40;

    public String nombre() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static List<String> nombres() {
        return Arrays.stream(values()).map(Papel::nombre).toList();
    }

    static Papel de(Mente quien, Vivencia una, Hecho hecho, Suceso suceso, Calendario calendario) {
        if (una.victima() == null) {
            return hecho.dano() > 0 ? VICTIMA : BENEFICIADO;
        }
        if (suceso != null && quien.persona.equals(suceso.beneficia())) {
            return BENEFICIADO;
        }
        return quien.esFamilia(una.victima()) ? FAMILIA : quien.autoridad ? AUTORIDAD
                : quien.aprecio(una.victima(), calendario) < ENEMISTAD ? ENEMIGO : una.via() == Vivencia.Via.OIDO ? OIDAS : TESTIGO;
    }
}
