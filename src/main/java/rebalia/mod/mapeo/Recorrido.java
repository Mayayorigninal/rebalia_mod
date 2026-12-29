package rebalia.mod.mapeo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.function.Predicate;
import rebalia.mod.mapeo.Vista.Celda;

/** El camino más corto a cada lugar desde uno, y cómo se dice con pocas esquinas. */
final class Recorrido {
    /** Subir un escalón cuesta como caminar otro par de bloques, para no saltar por los muebles. */
    private static final double ESCALON = 2;

    private final Vista vista;
    private final Map<Celda, Celda> deDonde = new HashMap<>();
    private final Map<Celda, Double> cuanto = new HashMap<>();
    /** Los lugares que ya son una esquina, con lo que se camina hasta ellos. */
    private final Map<Celda, Double> esquinas = new LinkedHashMap<>();
    private Celda meta;

    /**
     * @param sePuede por dónde se camina
     * @param hasta   al llegar a uno así ya no se busca más. Puede ser null, para ir a todas partes
     */
    Recorrido(Vista vista, Cuartos cuartos, Celda desde, Predicate<Celda> sePuede, Predicate<Celda> hasta) {
        this.vista = vista;
        esquinas.put(desde, 0.0);
        cuanto.put(desde, 0.0);
        record Paso(Celda celda, double cuesta) {
        }
        var cola = new PriorityQueue<>(Comparator.comparingDouble(Paso::cuesta));
        cola.add(new Paso(desde, 0));
        while (!cola.isEmpty()) {
            Paso paso = cola.poll();
            if (paso.cuesta > cuanto.get(paso.celda)) {
                continue;
            }
            if (hasta != null && hasta.test(paso.celda)) {
                meta = paso.celda;
                return;
            }
            cuartos.vecinas(paso.celda, otra -> {
                double cuesta = paso.cuesta + 1 + (Math.abs(otra.y() - paso.celda.y()) > 0.3 ? ESCALON : 0);
                if (sePuede.test(otra) && cuesta < cuanto.getOrDefault(otra, Double.MAX_VALUE)) {
                    cuanto.put(otra, cuesta);
                    deDonde.put(otra, paso.celda);
                    cola.add(new Paso(otra, cuesta));
                }
            });
        }
    }

    /** El primero que cumplió «hasta», o null. */
    Celda meta() {
        return meta;
    }

    boolean llega(Celda celda) {
        return cuanto.containsKey(celda);
    }

    double cuanto(Celda celda) {
        return cuanto.getOrDefault(celda, Double.MAX_VALUE);
    }

    /** De alguna esquina de otro pasillo hasta ahí. Vacío si ya se podía llegar a ese lugar. */
    List<Celda> pasillo(Celda celda) {
        List<Celda> pasillo = new ArrayList<>();
        if (!esquinas.containsKey(celda)) {
            anotar(celda, pasillo);
        }
        return pasillo;
    }

    private void anotar(Celda celda, List<Celda> pasillo) {
        Celda cerca = null;
        double menor = Double.MAX_VALUE;
        for (Map.Entry<Celda, Double> esquina : esquinas.entrySet()) {
            double total = esquina.getValue() + distancia(esquina.getKey(), celda);
            if (total < menor && derecho(esquina.getKey(), celda)) {
                menor = total;
                cerca = esquina.getKey();
            }
        }
        if (cerca == null) {
            // Hasta donde se alcanza a ver de regreso por el camino más corto.
            cerca = deDonde.get(celda);
            for (Celda atras = deDonde.get(cerca); atras != null && derecho(atras, celda); atras = deDonde.get(atras)) {
                cerca = atras;
            }
            if (!esquinas.containsKey(cerca)) {
                anotar(cerca, pasillo);
            }
        }
        if (pasillo.isEmpty()) {
            pasillo.add(cerca);
        }
        pasillo.add(celda);
        esquinas.put(celda, esquinas.get(cerca) + distancia(cerca, celda));
    }

    private static double distancia(Celda a, Celda b) {
        return a.lugar().distancia(b.lugar());
    }

    /** Si se ve libre de punta a punta: sin pisar un mueble ni rozar una esquina. */
    private boolean derecho(Celda a, Celda b) {
        double largo = Math.hypot(b.x() - a.x(), b.z() - a.z());
        int pasos = Math.max(1, (int) Math.ceil(largo * 3));
        for (int i = 0; i <= pasos; i++) {
            double parte = (double) i / pasos;
            double x = a.x() + 0.5 + (b.x() - a.x()) * parte;
            double z = a.z() + 0.5 + (b.z() - a.z()) * parte;
            for (int lado = -1; lado <= 1; lado++) {
                double haciaX = largo == 0 ? 0 : -(b.z() - a.z()) / largo * 0.25 * lado;
                double haciaZ = largo == 0 ? 0 : (b.x() - a.x()) / largo * 0.25 * lado;
                if (!pasa((int) Math.floor(x + haciaX), (int) Math.floor(z + haciaZ), a.y() + (b.y() - a.y()) * parte)) {
                    return false;
                }
            }
        }
        return vista.seCamina(a, b);
    }

    private boolean pasa(int x, int z, double y) {
        double suelo = vista.suelo(x, z, y);
        return !Double.isNaN(suelo) && cuanto.containsKey(new Celda(x, suelo, z));
    }
}
