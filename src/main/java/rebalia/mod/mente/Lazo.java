package rebalia.mod.mente;

/**
 * Lo que alguien siente por otra persona, que puede ser un jugador.
 *
 * @param aprecio de -100 a 100, en la fecha de {@code cuando}
 * @param trato   cuántas veces se han hablado
 * @param es      qué es de quien lo siente, o null si no son familia
 * @param cuando  en ticks del {@link Calendario} de esa persona
 */
public record Lazo(double aprecio, int trato, Parentesco es, long cuando) {
    /** Días sin verse en que se enfría a la mitad. */
    private static final double SE_ENFRIA = 40;
    /** A la familia siempre se le guarda algo de cariño. */
    private static final double DE_FAMILIA = 35;

    public boolean esFamilia() {
        return es != null;
    }

    /** Lo que siente ahora, contando que sin trato se enfría. */
    public double aprecio(long ahora) {
        double base = esFamilia() ? DE_FAMILIA : 0;
        double queda = Math.pow(0.5, Math.max(0, ahora - cuando) / (SE_ENFRIA * Calendario.DIA));
        return base + (aprecio - base) * queda;
    }

    /** Cuesta más mientras más cerca está del extremo, para que no todos terminen en cariño u odio. */
    Lazo mover(double cuanto, long ahora) {
        double antes = aprecio(ahora);
        double freno = Math.signum(cuanto) == Math.signum(antes) ? 1 - Math.abs(antes) / 100 : 1;
        return new Lazo(Math.max(-100, Math.min(100, antes + cuanto * freno)), trato, es, ahora);
    }

    Lazo platicaron() {
        return new Lazo(aprecio, trato + 1, es, cuando);
    }
}
