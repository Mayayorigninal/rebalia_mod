package rebalia.mod.mente;

/**
 * Algo que alguien se propuso hacer con otra persona. Lo intenta cuando tiene un rato libre, hasta que lo logra o se le pasa.
 *
 * @param vence en ticks del pueblo
 */
public record Meta(Proposito que, String con, int intentos, long vence) {
    private static final int INTENTOS = 3;

    boolean sigue(long ahora) {
        return intentos < INTENTOS && ahora < vence;
    }

    Meta otraVez() {
        return new Meta(que, con, intentos + 1, vence);
    }
}
