package rebalia.mod.mente;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Lo que alguien extraña si pasa días sin ello. Comer y dormir ya están en su agenda. El orden no debe cambiar: se guarda. */
public enum Necesidad {
    COMPANIA(2, Rasgo.SOCIABLE, true, null), FAMILIA(4, null, true, "familia"), TRANQUILIDAD(3, Rasgo.SOCIABLE, false, "naturaleza"),
    NOVEDAD(5, Rasgo.VALOR, true, null), FE(4, null, true, "fe");

    private final double dias;
    private final Rasgo rasgo;
    private final boolean conMucho;
    private final String importa;

    /**
     * @param dias     en cuántos baja a la mitad
     * @param conMucho si la siente más quien tiene mucho de ese rasgo, o quien tiene poco
     * @param importa  quien valora esto la siente el doble, o null
     */
    Necesidad(double dias, Rasgo rasgo, boolean conMucho, String importa) {
        this.dias = dias;
        this.rasgo = rasgo;
        this.conMucho = conMucho;
        this.importa = importa;
    }

    /** Qué tan satisfecha está, de 0 a 100, si la última vez fue hace esos días. */
    double nivel(Caracter caracter, double hace) {
        double prisa = rasgo == null ? 1 : conMucho ? caracter.fuerza(rasgo) : 2 - caracter.fuerza(rasgo);
        if (importa != null) {
            prisa *= caracter.valor(importa) >= Rasgo.ALTO ? 1.6 : this == FE ? 0.3 : 1;
        }
        return 100 * Math.pow(0.5, hace * prisa / dias);
    }

    public static List<String> nombres() {
        return Arrays.stream(values()).map(Necesidad::nombre).toList();
    }

    public String nombre() {
        return name().toLowerCase(Locale.ROOT);
    }
}
