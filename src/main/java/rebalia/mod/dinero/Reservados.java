package rebalia.mod.dinero;

/** Los objetos que son dinero. Solo se mueven por la caja, que lo anota todo y respeta los topes. */
public final class Reservados {
    /** Sus ids no cambian aunque cambien su nombre y su dibujo: así están escritos en los mundos. */
    public static final String MONEDA = "moneda_t";

    private Reservados() {
    }

    /** @param objeto escrito como en /give */
    public static boolean esMoneda(String objeto) {
        return objeto.startsWith("rebalia_mod:" + MONEDA);
    }
}
