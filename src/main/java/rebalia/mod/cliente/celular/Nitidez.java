// Origen: Blockphone, common/src/main/java/dev/blockphone/client/PhoneHd.java
package rebalia.mod.cliente.celular;

/**
 * Que cada punto del celular ocupe un número entero de puntos de la pantalla (2, 3 o 4, nunca 3.7). Así las letras no salen con
 * unas líneas más gruesas que otras.
 */
public final class Nitidez {
    private static int puntos;

    private Nitidez() {
    }

    /** Desde aquí el celular se dibuja con tantos puntos de pantalla por cada punto suyo. */
    static void empezar(int cuantos) {
        puntos = cuantos;
    }

    static void terminar() {
        puntos = 0;
    }

    /** Puntos de pantalla por cada punto del celular, o 0 si no son un número entero. */
    static int puntos() {
        return puntos;
    }

    /** Ese tamaño, ajustado para que las letras y los objetos sigan nítidos. */
    public static float tamano(float cual) {
        return puntos <= 0 || cual <= 0 ? cual : Math.max(1, Math.round(cual * puntos)) / (float) puntos;
    }

    /** Esa posición, ajustada a un punto entero de la pantalla. */
    public static float lugar(float cual) {
        return puntos <= 0 ? cual : Math.round(cual * puntos) / (float) puntos;
    }
}
