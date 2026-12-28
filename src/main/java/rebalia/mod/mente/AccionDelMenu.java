package rebalia.mod.mente;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Algo que un jugador puede hacerle a alguien desde el menú, como contarle un chiste. Están en mente/acciones.yml.
 *
 * @param nombre  lo que se lee en el botón
 * @param base    qué tan fácil sale bien; lo demás lo sube o lo baja
 * @param quiere  cuánto pesa el cariño que le tiene
 * @param inclina los rasgos y valores que la hacen más fácil, y con menos los que la hacen más difícil
 * @param cambia  lo que cambia lo que siente, si sale bien
 * @param gusta   lo mismo, con cuánto le atrae
 * @param deja    el suceso que recuerda, según cómo salga
 * @param paso    cómo se cuenta lo que pasó, con {npc}
 * @param noPaso  lo mismo, si no salió bien
 * @param pide    lo que hace falta para que se pueda
 */
public record AccionDelMenu(String id, Grupo grupo, String nombre, double base, double quiere, Map<String, Double> inclina, Lazo.Cambia cambia,
                            double gusta, Map<Fin, String> deja, String paso, String noPaso, Pide pide) {
    /** Estas son de pareja, digan lo que digan los archivos. */
    private static final Set<String> DE_PAREJA = Set.of("coquetear", "besar", "salir_juntos", "casarse", "tener_hijo");

    /** El orden no debe cambiar: viaja por la red como número. */
    public enum Grupo {
        HABLAR, CARINO, FAMILIA, ENEMIGO, HACER;

        public String nombre() {
            return name().toLowerCase(Locale.ROOT);
        }

        static List<String> nombres() {
            return Arrays.stream(values()).map(Grupo::nombre).toList();
        }
    }

    /** Cómo le cayó, de mejor a peor, y con cuántos puntos. */
    public enum Fin {
        MUY_BIEN(40, 1.5), BIEN(10, 1), INCOMODO(-15, -0.3), MAL(Double.NEGATIVE_INFINITY, -1);

        private final double desde;
        final double cuanto;

        Fin(double desde, double cuanto) {
            this.desde = desde;
            this.cuanto = cuanto;
        }

        static Fin con(double puntos) {
            return Arrays.stream(values()).filter(uno -> puntos >= uno.desde).findFirst().orElse(MAL);
        }

        public String nombre() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static List<String> nombres() {
            return Arrays.stream(values()).map(Fin::nombre).toList();
        }
    }

    /**
     * @param pareja si solo se puede con su pareja
     * @param novios si solo se puede con quien ya sale
     * @param mal    si solo se puede con quien se lleva mal
     * @param animo  si solo se puede cuando no está bien
     * @param gusta  cuánto le debe atraer, de 0 a 100
     */
    public record Pide(boolean pareja, boolean novios, boolean mal, boolean animo, double gusta) {
    }

    /** Lo que de verdad pasó, sin lo que cada quien sintió. */
    public String ocurrio(Fin fin, String npc) {
        return (fin == Fin.MUY_BIEN || fin == Fin.BIEN ? paso : noPaso).replace("{npc}", npc);
    }

    /** Si es de pareja, y por eso solo entre adultos sin parentesco. */
    public boolean esDePareja() {
        return gusta != 0 || pide.pareja || pide.novios || pide.gusta > 0 || DE_PAREJA.contains(id);
    }

    /** Si es para hacerle daño: entonces, mientras peor sale, más duele. */
    public boolean esMala() {
        return cambia.carino() < 0;
    }
}
