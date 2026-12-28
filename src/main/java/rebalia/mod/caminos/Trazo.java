package rebalia.mod.caminos;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;

/** Lo que alguien caminó mientras grababa un camino, y cómo dejarlo en los pocos puntos que hacen falta. */
final class Trazo {
    /** El camino guardado puede separarse hasta esto de lo que se caminó. */
    private static final double TOLERANCIA = 1;
    private static final double ENTRE_HUELLAS = 0.3;

    /**
     * @param punto nombre del punto por el que pasó, o null. Los que tienen nombre y las puertas no se quitan
     */
    record Huella(String punto, double x, double y, double z, boolean puerta) {
        private boolean fija() {
            return punto != null || puerta;
        }

        double distancia(double otraX, double otraY, double otraZ) {
            double dx = x - otraX;
            double dy = y - otraY;
            double dz = z - otraZ;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
    }

    private final List<Huella> huellas = new ArrayList<>();

    /** Anota por dónde va, si ya avanzó algo desde la última vez. */
    void pisar(Huella nueva) {
        Huella ultima = huellas.isEmpty() ? null : huellas.getLast();
        if (ultima != null && nueva.punto != null && nueva.punto.equals(ultima.punto) || ultima != null
                && !(nueva.fija() && !ultima.fija()) && ultima.distancia(nueva.x, nueva.y, nueva.z) < ENTRE_HUELLAS) {
            return;
        }
        huellas.add(nueva);
    }

    List<Huella> huellas() {
        return huellas;
    }

    /**
     * Las esquinas del recorrido, con el principio y el final.
     *
     * @param seCamina si se puede ir derecho entre dos lugares
     */
    static List<Huella> esquinas(List<Huella> huellas, BiPredicate<Huella, Huella> seCamina) {
        List<Huella> esquinas = new ArrayList<>(huellas.subList(0, Math.min(1, huellas.size())));
        int desde = 0;
        for (int i = 1; i < huellas.size(); i++) {
            if (huellas.get(i).fija() || i == huellas.size() - 1) {
                simplificar(huellas, desde, i, seCamina, esquinas);
                esquinas.add(huellas.get(i));
                desde = i;
            }
        }
        return esquinas;
    }

    /** Si se puede ir derecho y casi por donde se caminó, basta la recta. Si no, se parte en el lugar más apartado. */
    private static void simplificar(List<Huella> huellas, int desde, int hasta, BiPredicate<Huella, Huella> seCamina,
                                    List<Huella> esquinas) {
        if (hasta - desde < 2) {
            return;
        }
        Huella a = huellas.get(desde);
        Huella b = huellas.get(hasta);
        double mayor = 0;
        int lejano = (desde + hasta) / 2;
        for (int i = desde + 1; i < hasta; i++) {
            double distancia = aLaRecta(huellas.get(i), a, b);
            if (distancia > mayor) {
                mayor = distancia;
                lejano = i;
            }
        }
        if (mayor > TOLERANCIA || !seCamina.test(a, b)) {
            simplificar(huellas, desde, lejano, seCamina, esquinas);
            esquinas.add(huellas.get(lejano));
            simplificar(huellas, lejano, hasta, seCamina, esquinas);
        }
    }

    private static double aLaRecta(Huella p, Huella a, Huella b) {
        double dx = b.x - a.x;
        double dy = b.y - a.y;
        double dz = b.z - a.z;
        double largo = dx * dx + dy * dy + dz * dz;
        double parte = largo == 0 ? 0 : Math.clamp(((p.x - a.x) * dx + (p.y - a.y) * dy + (p.z - a.z) * dz) / largo, 0, 1);
        return p.distancia(a.x + dx * parte, a.y + dy * parte, a.z + dz * parte);
    }
}
