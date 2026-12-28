package rebalia.mod.mente;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Lo que alguien decidió sobre otra persona después de varias cosas. Se dice una sola vez.
 *
 * @param dicha si ya se lo dijo
 */
public record Conclusion(Clase clase, boolean dicha) {
    /** El orden no debe cambiar: se guarda como número. */
    public enum Clase {
        ME_EQUIVOQUE, SE_PUEDE_CONTAR, CUIDADO_CON;

        public String nombre() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static List<String> nombres() {
            return Arrays.stream(values()).map(Clase::nombre).toList();
        }
    }

    /** Desde aquí, de 100, ya tiene una idea clara de alguien. */
    static final double CLARA = 25;

    /**
     * @param antes  la idea que tenía de esa persona, de -100 a 100
     * @param ultima lo que había concluido, o null
     * @return lo que concluye ahora, o null si nada nuevo
     */
    static Conclusion de(double antes, double ahora, Conclusion ultima) {
        boolean desconfiaba = ultima != null && ultima.clase == Clase.CUIDADO_CON;
        if (desconfiaba && antes <= 0 && ahora > 0) {
            return new Conclusion(Clase.ME_EQUIVOQUE, false);
        }
        if (antes < CLARA && ahora >= CLARA && (ultima == null || ultima.clase != Clase.SE_PUEDE_CONTAR)) {
            return new Conclusion(Clase.SE_PUEDE_CONTAR, false);
        }
        return antes > -CLARA && ahora <= -CLARA && !desconfiaba ? new Conclusion(Clase.CUIDADO_CON, false) : null;
    }
}
