package rebalia.mod.mapeo;

import rebalia.mod.casas.Casa.Lugar;
import rebalia.mod.casas.Mueble;

/** Lo que hay que saber del mundo para entender una casa. Así se prueba sin Minecraft. */
public interface Vista {
    /** Un bloque. */
    record Bloque(int x, int y, int z) {
        double distancia(Celda celda) {
            return Math.sqrt((x - celda.x()) * (x - celda.x()) + (y - celda.y()) * (y - celda.y()) + (z - celda.z()) * (z - celda.z()));
        }
    }

    /** Donde alguien se puede parar: el centro de un bloque, a la altura de su suelo. */
    record Celda(int x, double y, int z) {
        Lugar lugar() {
            return new Lugar(x + 0.5, y, z + 0.5);
        }

        /** El bloque en el que están sus pies. */
        Bloque pies() {
            return new Bloque(x, (int) Math.floor(y + 0.1), z);
        }

        /** El bloque que pisa. */
        Bloque piso() {
            return new Bloque(x, (int) Math.floor(y - 0.01), z);
        }
    }

    /** La altura del suelo a un escalón o menos de «cerca», o NaN si no hay o no cabe una persona. En una puerta sí cabe, abierta o cerrada. */
    double suelo(int x, int z, double cerca);

    boolean techo(Celda celda);

    /** Qué es ese bloque, o null si no le sirve a nadie. Una escalera por la que se sube no es un asiento. */
    Mueble mueble(Bloque bloque);

    /** De una cama, su almohada; de lo demás, el mismo bloque. */
    Bloque principal(Bloque bloque);

    /** Si se camina derecho, de ida y de vuelta. */
    boolean seCamina(Celda a, Celda b);
}
