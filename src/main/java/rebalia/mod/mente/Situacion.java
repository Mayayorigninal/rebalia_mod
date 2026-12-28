package rebalia.mod.mente;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Un peligro ante el que alguien tiene que decidir. De menos a más grave: lo grave interrumpe a lo que lo es menos. */
public enum Situacion {
    SE_ESCAPA, RUIDO, VE_UN_MONSTRUO, ATACAN_A_OTRO, ATACAN_A_QUIEN_QUIERE, LO_PERSIGUE_UN_MONSTRUO, LE_PEGAN, SON_MUCHOS, MALHERIDO;

    public String nombre() {
        return name().toLowerCase(Locale.ROOT);
    }

    static List<String> nombres() {
        return Arrays.stream(values()).map(Situacion::nombre).toList();
    }
}
