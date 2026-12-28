package rebalia.mod.mente;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * En qué cree alguien. Se escriben en mente/fes.yml.
 *
 * @param nombre    con artículo, como «la Lámpara»
 * @param principal si es la del pueblo: casi todos creen en ella
 * @param capa      lo que cambia en quien cree
 */
public record Fe(String id, String nombre, boolean principal, Capa capa) {
    public static final String NINGUNA = "ninguna";

    /** Qué tanto cree cada quien. */
    public enum Devocion {
        MUCHA(1), NORMAL(0.5), POCA(0.1);

        final double cuanto;

        Devocion(double cuanto) {
            this.cuanto = cuanto;
        }

        public String nombre() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static List<String> nombres() {
            return Arrays.stream(values()).map(Devocion::nombre).toList();
        }

        static Devocion conNombre(String nombre) {
            return Arrays.stream(values()).filter(una -> una.nombre().equals(nombre)).findFirst().orElse(null);
        }
    }
}
