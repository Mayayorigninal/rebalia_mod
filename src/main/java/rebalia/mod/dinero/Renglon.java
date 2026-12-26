package rebalia.mod.dinero;

import rebalia.mod.dialogo.Condicion;

/**
 * Una cosa que una tienda vende o compra.
 *
 * @param seVende    si la tienda la vende; si no, la compra
 * @param objeto     escrito como en /give
 * @param cantidad   cuántos van por ese precio
 * @param precio     en monedas de tier 1
 * @param hay        cuántas veces se puede comprar o vender hasta que se surta, o {@link #SIN_LIMITE}
 * @param surte      cuántas veces recupera por día del juego
 * @param cualquiera si compra también lo gastado, encantado o con nombre
 * @param si         cuándo se ofrece
 * @param motivo     lo que se lee cuando no se cumple, o null para que ni salga
 */
public record Renglon(boolean seVende, String objeto, int cantidad, long precio, int hay, int surte, boolean cualquiera,
                      Condicion si, String motivo, int linea) {
    public static final int SIN_LIMITE = -1;

    /** La distingue de las demás de su tienda. */
    public String clave() {
        return (seVende ? "vende " : "compra ") + cantidad + " " + objeto;
    }

    /** El objeto sin lo que lleve entre corchetes. */
    public String id() {
        String id = objeto.replaceFirst("\\[.*", "");
        return id.contains(":") ? id : "minecraft:" + id;
    }
}
