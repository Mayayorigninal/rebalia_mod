package rebalia.mod.dialogo;

/** Objetos o dinero que el jugador debe entregar. */
public record Pedido(String objeto, int cantidad) {
    /** En vez de un objeto: dinero, en monedas de tier 1. */
    public static final String MONEDAS = "monedas";

    /** En vez de un objeto: lo que traiga en la mano y se pueda regalar. */
    public static final String ALGO = "algo";

    public boolean esDinero() {
        return objeto.equals(MONEDAS);
    }
}
