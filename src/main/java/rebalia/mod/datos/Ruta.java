package rebalia.mod.datos;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Un recorrido por los caminos marcados. No cambia después de crearse, así que muchos NPCs comparten la misma.
 * Todo se pide por «avance»: los bloques recorridos desde el principio, por el centro del camino.
 */
public final class Ruta {
    private static final double DESVIO_MAXIMO = 1.5;
    /** Bloques que tarda en pasar del centro a su lado del camino, al salir de una puerta o de una esquina. */
    private static final double TRANSICION = 1.5;
    /** Lo mismo en una calle ancha, por cada bloque que se aparta: si no, iría casi de lado. */
    private static final double TRANSICION_POR_BLOQUE = 2.5;
    /** Entre qué distancias del centro se camina si no se sabe cuánto mide la calle. */
    private static final double CARRIL_MINIMO = 0.2;
    private static final double CARRIL_MAXIMO = 0.55;
    /** Lo que se deja libre junto a la orilla: medio cuerpo y un poco. */
    private static final double ORILLA = 0.6;

    private final List<Punto> puntos;
    /** Cuánto mide de orilla a orilla cada tramo, o 0. */
    private final List<Double> anchos;
    private final double[] acumulado;
    private final float[] giros;
    // Hacia dónde queda la derecha en cada tramo, y cuánto se aparta cada esquina por cada bloque a la derecha.
    private final double[] derechaX;
    private final double[] derechaZ;
    private final double[] desvioX;
    private final double[] desvioZ;
    /** Lo más que se puede ir a la derecha en cada tramo y en cada punto. */
    private final double[] alcance;
    private final double[] alcanceEnPunto;

    public Ruta(List<Punto> puntos) {
        this(puntos, Collections.nCopies(Math.max(0, puntos.size() - 1), 0.0));
    }

    /** @param anchos cuánto mide de orilla a orilla cada tramo, o 0 si no se sabe */
    public Ruta(List<Punto> puntos, List<Double> anchos) {
        if (puntos.isEmpty()) {
            throw new IllegalArgumentException("Una ruta necesita al menos un punto");
        }
        if (anchos.size() != puntos.size() - 1) {
            throw new IllegalArgumentException("Una ruta lleva un ancho por tramo");
        }
        this.puntos = List.copyOf(puntos);
        this.anchos = List.copyOf(anchos);
        int cantidad = this.puntos.size();
        acumulado = new double[cantidad];
        giros = new float[Math.max(1, cantidad - 1)];
        derechaX = new double[giros.length];
        derechaZ = new double[giros.length];
        desvioX = new double[cantidad];
        desvioZ = new double[cantidad];
        alcance = new double[giros.length];
        alcanceEnPunto = new double[cantidad];
        Arrays.fill(alcanceEnPunto, Double.MAX_VALUE);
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
            // En un tramo corto no hay lugar para abrirse y volver.
            alcance[i - 1] = Math.max(CARRIL_MAXIMO, Math.min(anchos.get(i - 1) / 2 - ORILLA, largo * 0.4));
            alcanceEnPunto[i - 1] = Math.min(alcanceEnPunto[i - 1], alcance[i - 1]);
            alcanceEnPunto[i] = alcance[i - 1];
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

    public List<Double> anchos() {
        return anchos;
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
     * Cuántos bloques a la derecha del centro va alguien en ese lugar. En las calles anchas hay más de donde escoger.
     *
     * @param lado de 0, el que va más al centro, a 1, el que va por la orilla
     */
    public double carril(double avance, double lado) {
        if (puntos.size() == 1) {
            return 0;
        }
        int i = tramo(avance);
        double suyo = CARRIL_MINIMO + (alcance[i] - CARRIL_MINIMO) * lado;
        double desde = avance - acumulado[i];
        double hasta = acumulado[i + 1] - avance;
        int extremo = desde < hasta ? i : i + 1;
        double enExtremo = CARRIL_MINIMO + (alcanceEnPunto[extremo] - CARRIL_MINIMO) * lado;
        double cerca = Math.max(0, Math.min(desde, hasta)) / transicion(suyo, acumulado[i + 1] - acumulado[i]);
        return enExtremo >= suyo || cerca >= 1 ? suyo : enExtremo + (suyo - enExtremo) * cerca;
    }

    private static double transicion(double carril, double largo) {
        return Math.min(Math.max(TRANSICION, Math.abs(carril) * TRANSICION_POR_BLOQUE), largo / 2);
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
        double transicion = transicion(carril, largo);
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
