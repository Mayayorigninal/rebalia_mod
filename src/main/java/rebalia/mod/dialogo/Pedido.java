package rebalia.mod.dialogo;

/** Objetos o dinero que el jugador debe entregar. */
public record Pedido(String objeto, int cantidad) {
    /** En vez de un objeto: dinero, en monedas de tier 1. */
    public static final String MONEDAS = "monedas";

    public boolean esDinero() {
        return objeto.equals(MONEDAS);
    }
}
