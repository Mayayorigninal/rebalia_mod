package rebalia.mod.datos;

import java.util.List;

/**
 * Un recorrido por los caminos marcados. No cambia después de crearse, así que muchos NPCs comparten la misma.
 * Todo se pide por «avance»: los bloques recorridos desde el principio, por el centro del camino.
 */
public final class Ruta {
    private static final double DESVIO_MAXIMO = 1.5;
    /** Bloques que tarda en pasar del centro a su lado del camino, al salir de una puerta o de una esquina. */
    private static final double TRANSICION = 1.5;

    private final List<Punto> puntos;
    private final double[] acumulado;
    private final float[] giros;
    // Hacia dónde queda la derecha en cada tramo, y cuánto se aparta cada esquina por cada bloque a la derecha.
    private final double[] derechaX;
    private final double[] derechaZ;
    private final double[] desvioX;
    private final double[] desvioZ;

    public Ruta(List<Punto> puntos) {
        if (puntos.isEmpty()) {
            throw new IllegalArgumentException("Una ruta necesita al menos un punto");
        }
        this.puntos = List.copyOf(puntos);
        int cantidad = this.puntos.size();
        acumulado = new double[cantidad];
        giros = new float[Math.max(1, cantidad - 1)];
        derechaX = new double[giros.length];
        derechaZ = new double[giros.length];
        desvioX = new double[cantidad];
        desvioZ = new double[cantidad];
        for (int i = 1; i < cantidad; i++) {
            Punto a = this.puntos.get(i - 1);
            Punto b = this.puntos.get(i);
            acumulado[i] = acumulado[i - 1] + a.distancia(b);
            giros[i - 1] = giro(b.x() - a.x(), b.z() - a.z());
            double largo = Math.hypot(b.x() - a.x(), b.z() - a.z());
            if (largo > 1e-6 && !(a.estrecho() && b.estrecho())) {
                // La derecha de quien camina hacia (x, z) es (-z, x).
                derechaX[i - 1] = -(b.z() - a.z()) / largo;
                derechaZ[i - 1] = (b.x() - a.x()) / largo;
            }
        }
        for (int i = 1; i < cantidad - 1; i++) {
            if (!this.puntos.get(i).estrecho()) {
                calcularDesvio(i);
            }
        }
    }

    /** Hacia dónde mira quien camina en esa dirección, en los grados que usa Minecraft. */
    public static float giro(double dx, double dz) {
        return (float) Math.toDegrees(Math.atan2(dz, dx)) - 90;
    }

    /** Donde se juntan las orillas de los dos tramos, para que nadie corte la esquina ni se salga de ella. */
    private void calcularDesvio(int i) {
        double coseno = derechaX[i - 1] * derechaX[i] + derechaZ[i - 1] * derechaZ[i];
        if (coseno < -0.99) {
            return;
        }
        double x = (derechaX[i - 1] + derechaX[i]) / (1 + coseno);
        double z = (derechaZ[i - 1] + derechaZ[i]) / (1 + coseno);
        double tamano = Math.sqrt(x * x + z * z);
        double tope = tamano > DESVIO_MAXIMO ? DESVIO_MAXIMO / tamano : 1;
        desvioX[i] = x * tope;
        desvioZ[i] = z * tope;
    }

    public double largo() {
        return acumulado[acumulado.length - 1];
    }

    public List<Punto> puntos() {
        return puntos;
    }

    public Punto inicio() {
        return puntos.getFirst();
    }

    public Punto fin() {
        return puntos.getLast();
    }

    /** El tramo, contado desde 0, en el que cae ese avance. */
    public int tramo(double avance) {
        int bajo = 0;
        int alto = Math.max(0, puntos.size() - 2);
        while (bajo < alto) {
            int medio = (bajo + alto) >>> 1;
            if (acumulado[medio + 1] <= avance) {
                bajo = medio + 1;
            } else {
                alto = medio;
            }
        }
        return bajo;
    }

    /** Avance al que se llega al punto número i. */
    public double avanceDe(int i) {
        return acumulado[i];
    }

    /**
     * @param carril bloques a la derecha del centro. En las puertas y en los extremos se vuelve al centro.
     */
    public Posicion en(double avance, double carril, Posicion salida) {
        if (puntos.size() == 1) {
            Punto unico = puntos.getFirst();
            return salida.poner(unico.x(), unico.y(), unico.z(), 0);
        }
        int i = tramo(avance);
        Punto a = puntos.get(i);
        Punto b = puntos.get(i + 1);
        double largo = acumulado[i + 1] - acumulado[i];
        double parte = largo < 1e-9 ? 1 : Math.clamp((avance - acumulado[i]) / largo, 0, 1);
        double x = derechaX[i];
        double z = derechaZ[i];
        double transicion = Math.min(TRANSICION, largo / 2);
        double alExtremo = Math.min(parte, 1 - parte) * largo;
        if (alExtremo < transicion) {
            int extremo = parte < 0.5 ? i : i + 1;
            double mezcla = alExtremo / transicion;
            x = desvioX[extremo] + (x - desvioX[extremo]) * mezcla;
            z = desvioZ[extremo] + (z - desvioZ[extremo]) * mezcla;
        }
        return salida.poner(a.x() + (b.x() - a.x()) * parte + x * carril, a.y() + (b.y() - a.y()) * parte,
                a.z() + (b.z() - a.z()) * parte + z * carril, giros[i]);
    }
}
