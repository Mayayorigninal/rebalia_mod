package rebalia.mod.caminos;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import rebalia.mod.caminos.Trazo.Huella;

/** Un mundo plano de pasto en el que se pintan calles. */
final class SueloFalso implements Suelo {
    static final double Y = 64;
    private final Map<List<Integer>, String> pintado = new HashMap<>();

    /** Pinta un rectángulo de bloques, con los dos extremos incluidos. «pared» estorba. */
    SueloFalso pintar(String bloque, int x1, int z1, int x2, int z2) {
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                pintado.put(List.of(x, z), bloque);
            }
        }
        return this;
    }

    @Override
    public double altura(double x, double z, double cerca) {
        return bloque(x, Y, z).equals("pared") ? Double.NaN : Y;
    }

    @Override
    public String bloque(double x, double y, double z) {
        return pintado.getOrDefault(List.of((int) Math.floor(x), (int) Math.floor(z)), "pasto");
    }

    @Override
    public boolean cubierto(double x, double y, double z) {
        return bloque(x, y, z).equals("piso");
    }

    @Override
    public boolean seCamina(Huella a, Huella b) {
        for (int i = 0; i <= 200; i++) {
            if (Double.isNaN(altura(a.x() + (b.x() - a.x()) * i / 200, a.z() + (b.z() - a.z()) * i / 200, Y))) {
                return false;
            }
        }
        return true;
    }

    /** Lo que queda al caminar por esas esquinas, titubeando un poco. */
    static List<Huella> andar(String desde, String hasta, double... esquinas) {
        Trazo trazo = new Trazo();
        trazo.pisar(new Huella(desde, esquinas[0], Y, esquinas[1], false));
        for (int i = 2; i < esquinas.length; i += 2) {
            double x = esquinas[i] - esquinas[i - 2];
            double z = esquinas[i + 1] - esquinas[i - 1];
            for (double paso = 0; paso <= Math.hypot(x, z); paso += 0.2) {
                double parte = paso / Math.hypot(x, z);
                double titubeo = Math.sin(paso) * 0.2;
                trazo.pisar(new Huella(null, esquinas[i - 2] + x * parte + titubeo, Y, esquinas[i - 1] + z * parte + titubeo, false));
            }
        }
        trazo.pisar(new Huella(hasta, esquinas[esquinas.length - 2], Y, esquinas[esquinas.length - 1], false));
        return trazo.huellas();
    }
}
