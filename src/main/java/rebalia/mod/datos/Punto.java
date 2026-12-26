package rebalia.mod.datos;

/**
 * Un lugar con nombre del mapa.
 *
 * @param mundo    dimensión, como «minecraft:overworld»
 * @param mira     hacia dónde mira quien llega, en grados, o NaN si da igual
 * @param radio    si es mayor que 0, quienes vienen aquí se reparten en ese círculo
 * @param estrecho si es una puerta o un pasillo: se cruza justo por el centro
 */
public record Punto(String nombre, String mundo, double x, double y, double z,
                    float mira, double radio, boolean estrecho) {
    public Punto(String nombre, double x, double y, double z) {
        this(nombre, "minecraft:overworld", x, y, z, Float.NaN, 0, false);
    }

    public double distancia(Punto otro) {
        return Math.sqrt((x - otro.x) * (x - otro.x) + (y - otro.y) * (y - otro.y) + (z - otro.z) * (z - otro.z));
    }
}
