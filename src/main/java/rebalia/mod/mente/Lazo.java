package rebalia.mod.mente;

/**
 * Lo que alguien siente por otra persona, que puede ser un jugador. Son medidas aparte: se puede querer a quien no se le
 * confía nada, y respetar a quien da miedo.
 *
 * @param carino    de -100 a 100. Es lo que llena el corazón que ve el jugador
 * @param confianza de -100 a 100: si cree lo que le dice. Baja rápido y sube lento
 * @param respeto   de -100 a 100: qué opina de lo que hace
 * @param miedo     de 0 a 100
 * @param gusta     de 0 a 100: si le atrae. Solo entre adultos sin parentesco
 * @param trato     cuántas veces se han hablado
 * @param es        qué es de quien lo siente, o null si no son familia
 * @param cuando    en ticks del {@link Calendario} de esa persona; los números son los de ese momento
 */
public record Lazo(double carino, double confianza, double respeto, double miedo, double gusta, int trato, Parentesco es, long cuando) {
    /** Días en que cada cosa se acerca a la mitad de lo normal si no se ven. */
    private static final double CARINO = 40;
    private static final double CONFIANZA = 69;
    private static final double RESPETO = 90;
    private static final double MIEDO = 9.5;
    private static final double GUSTA = 60;
    /** A la familia siempre se le guarda algo. */
    private static final double DE_FAMILIA = 35;

    /** Lo que cambia de una vez. */
    public record Cambia(double carino, double confianza, double respeto, double miedo) {
        Cambia por(double cuanto) {
            return new Cambia(carino * cuanto, confianza * cuanto, respeto * cuanto, miedo * cuanto);
        }
    }

    /** Uno que empieza, o que alguien escribió en un archivo: quien quiere a alguien también le tiene confianza. */
    public static Lazo nuevo(double carino, Parentesco es, long cuando) {
        return new Lazo(carino, carino * 0.8, carino * 0.3, 0, 0, 0, es, cuando);
    }

    public boolean esFamilia() {
        return es != null;
    }

    private static double hacia(double base, double valor, double dias, double mitad) {
        return valor == base || dias <= 0 ? valor : base + (valor - base) * Math.pow(0.5, dias / mitad);
    }

    private double dias(long ahora) {
        return (double) (ahora - cuando) / Calendario.DIA;
    }

    /** Lo que lo quiere ahora, contando que sin trato se enfría. */
    public double carino(long ahora) {
        return hacia(esFamilia() ? DE_FAMILIA : 0, carino, dias(ahora), CARINO);
    }

    /** El mismo, con lo que ya se enfrió o se le pasó. */
    public Lazo ahora(long ahora) {
        double dias = dias(ahora);
        return dias <= 0 ? this : new Lazo(carino(ahora), hacia(esFamilia() ? DE_FAMILIA * 0.8 : 0, confianza, dias, CONFIANZA),
                hacia(0, respeto, dias, RESPETO), hacia(0, miedo, dias, MIEDO), hacia(0, gusta, dias, GUSTA), trato, es, ahora);
    }

    Lazo mover(Cambia cuanto, long ahora) {
        Lazo antes = ahora(ahora);
        return new Lazo(frenado(antes.carino, cuanto.carino), frenado(antes.confianza, cuanto.confianza), frenado(antes.respeto, cuanto.respeto),
                Math.max(0, frenado(antes.miedo, cuanto.miedo)), antes.gusta, trato, es, Math.max(ahora, cuando));
    }

    /** Cuesta más mientras más cerca está del extremo, para que no todos terminen en cariño u odio. */
    private static double frenado(double antes, double cuanto) {
        double freno = cuanto * antes > 0 ? 1 - Math.abs(antes) / 100 : 1;
        return Math.max(-100, Math.min(100, antes + cuanto * freno));
    }

    Lazo con(Parentesco otro) {
        return new Lazo(carino, confianza, respeto, miedo, gusta, trato, otro, cuando);
    }

    Lazo conGusta(double cuanto) {
        return new Lazo(carino, confianza, respeto, miedo, Math.max(0, Math.min(100, cuanto)), trato, es, cuando);
    }

    Lazo platicaron() {
        return new Lazo(carino, confianza, respeto, miedo, gusta, trato + 1, es, cuando);
    }
}
