package rebalia.mod.datos;

import java.util.List;

/**
 * Un lugar con nombre del mapa.
 *
 * @param mundo    dimensión, como «minecraft:overworld»
 * @param mira     hacia dónde mira quien llega, en grados, o NaN si da igual
 * @param radio    si es mayor que 0, quienes vienen aquí se reparten en ese círculo
 * @param estrecho si es una puerta o un pasillo: se cruza justo por el centro
 * @param techo    si ahí no llueve
 * @param seLlama  cómo le dice la gente, como «el muelle», o null
 * @param sirvePara para qué necesidades sirve ir ahí, como «fe» o «tranquilidad»
 */
public record Punto(String nombre, String mundo, double x, double y, double z,
                    float mira, double radio, boolean estrecho, boolean techo, String seLlama, List<String> sirvePara) {
    public Punto(String nombre, String mundo, double x, double y, double z, float mira, double radio, boolean estrecho, boolean techo, String seLlama) {
        this(nombre, mundo, x, y, z, mira, radio, estrecho, techo, seLlama, List.of());
    }

    public Punto(String nombre, String mundo, double x, double y, double z, float mira, double radio, boolean estrecho) {
        this(nombre, mundo, x, y, z, mira, radio, estrecho, false, null);
    }

    public Punto(String nombre, double x, double y, double z) {
        this(nombre, "minecraft:overworld", x, y, z, Float.NaN, 0, false);
    }

    public double distancia(Punto otro) {
        return Math.sqrt((x - otro.x) * (x - otro.x) + (y - otro.y) * (y - otro.y) + (z - otro.z) * (z - otro.z));
    }
}
