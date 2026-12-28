package rebalia.mod.casas;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Un edificio donde se vive o se trabaja. Con él basta para saber cuántos caben y dónde: cada cama es un vecino.
 *
 * @param seLlama  cómo le dice la gente, como «la panadería», o null
 * @param caja     hasta dónde llega, o null si no se sabe
 * @param pasillos por dónde se camina de la calle a cada mueble. Si faltan, se va derecho desde la primera puerta
 */
public record Casa(String id, String archivo, int linea, String seLlama, String mundo, Caja caja, List<Sitio> puertas, List<Sitio> camas,
                   List<Sitio> asientos, List<Sitio> puestos, List<List<Lugar>> pasillos) {
    /** Dónde se para alguien. */
    public record Lugar(double x, double y, double z) {
        public double distancia(Lugar otro) {
            return Math.sqrt((x - otro.x) * (x - otro.x) + (y - otro.y) * (y - otro.y) + (z - otro.z) * (z - otro.z));
        }

        boolean es(Lugar otro) {
            return distancia(otro) < 0.3;
        }
    }

    /**
     * Donde se para quien usa un mueble o cruza una puerta.
     *
     * @param mira en grados, o NaN si da igual
     * @param de   de qué oficio es un puesto, o null
     */
    public record Sitio(Lugar en, float mira, String de) {
    }

    /** De esquina a esquina, con las dos incluidas. */
    public record Caja(int x1, int y1, int z1, int x2, int y2, int z2) {
        public static Caja de(double[] a, double[] b) {
            return new Caja((int) Math.min(a[0], b[0]), (int) Math.min(a[1], b[1]), (int) Math.min(a[2], b[2]),
                    (int) Math.max(a[0], b[0]), (int) Math.max(a[1], b[1]), (int) Math.max(a[2], b[2]));
        }

        public boolean tiene(double x, double y, double z) {
            return x >= x1 && x < x2 + 1 && y >= y1 && y < y2 + 1 && z >= z1 && z < z2 + 1;
        }
    }

    /** Cuántas personas viven bien aquí. */
    public int cupo() {
        return camas.size();
    }

    /** Lo que tiene, por cómo se llama su punto en el mapa: «casa_3_cama_1». */
    Map<String, List<Sitio>> muebles() {
        return Map.of("puerta", puertas, "cama", camas, "asiento", asientos, "puesto", puestos);
    }

    /** El punto de su mueble con ese número, desde 0. */
    public String punto(String mueble, int numero) {
        return id + "_" + mueble + "_" + (numero + 1);
    }

    boolean estaAdentro(Lugar lugar) {
        return caja != null && caja.tiene(lugar.x, lugar.y + 0.1, lugar.z);
    }

    /** Donde está quien nada más está en la casa. */
    Lugar centro() {
        return Stream.of(asientos, puestos, camas, puertas).flatMap(List::stream).map(Sitio::en).findFirst().orElseThrow();
    }

    /** Cómo se le dice a quien administra. */
    public String nombre() {
        return seLlama == null ? "«" + id + "»" : seLlama;
    }
}
