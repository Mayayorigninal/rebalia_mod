package rebalia.mod.datos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/** El mapa de puntos y calles marcadas a mano. Aquí se buscan las rutas, sin mirar los bloques del mundo. */
public final class Caminos {
    public static final Caminos VACIOS = new Caminos(List.of(), List.of());

    private final List<Punto> puntos;
    private final Map<String, Integer> indices = new HashMap<>();
    private final int[][] vecinos;
    /** El ancho de la calle hacia cada vecino, en el mismo orden. */
    private final double[][] anchos;
    /** Las calles que nadie escribió: las de adentro de las casas y cómo llegan a la calle. */
    private final Set<Long> agregados = new HashSet<>();
    private final Map<Integer, int[]> arboles = new HashMap<>();
    private final Map<Long, Ruta> rutas = new HashMap<>();

    public Caminos(Collection<Punto> puntos, Collection<Calle> calles) {
        this(puntos, calles, List.of());
    }

    /** @param agregadas las que pone el mod por su cuenta; se caminan igual, pero no salen en {@link #tramos} */
    public Caminos(Collection<Punto> puntos, Collection<Calle> calles, Collection<Calle> agregadas) {
        this.puntos = List.copyOf(puntos);
        for (int i = 0; i < this.puntos.size(); i++) {
            indices.put(this.puntos.get(i).nombre(), i);
        }
        List<Map<Integer, Double>> lados = new ArrayList<>();
        this.puntos.forEach(punto -> lados.add(new LinkedHashMap<>()));
        for (Calle calle : calles) {
            unir(calle, lados, false);
        }
        for (Calle calle : agregadas) {
            unir(calle, lados, true);
        }
        vecinos = lados.stream().map(uno -> uno.keySet().stream().mapToInt(Integer::intValue).toArray()).toArray(int[][]::new);
        anchos = lados.stream().map(uno -> uno.values().stream().mapToDouble(Double::doubleValue).toArray()).toArray(double[][]::new);
    }

    private void unir(Calle calle, List<Map<Integer, Double>> lados, boolean agregada) {
        for (int i = 1; i < calle.puntos().size(); i++) {
            int a = indices.get(calle.puntos().get(i - 1));
            int b = indices.get(calle.puntos().get(i));
            if (a != b) {
                if (agregada && !lados.get(a).containsKey(b)) {
                    agregados.add(clave(Math.min(a, b), Math.max(a, b)));
                }
                lados.get(a).merge(b, calle.ancho(), Math::max);
                lados.get(b).merge(a, calle.ancho(), Math::max);
            }
        }
    }

    private static long clave(int a, int b) {
        return (long) a << 32 | b;
    }

    /** Cuánto mide de orilla a orilla la calle entre dos puntos seguidos, o 0 si no se sabe. */
    public double ancho(String desde, String hasta) {
        return ancho(indices.get(desde), (int) indices.get(hasta));
    }

    private double ancho(int desde, int hasta) {
        for (int i = 0; i < vecinos[desde].length; i++) {
            if (vecinos[desde][i] == hasta) {
                return anchos[desde][i];
            }
        }
        return 0;
    }

    public Punto punto(String nombre) {
        Integer indice = indices.get(nombre);
        return indice == null ? null : puntos.get(indice);
    }

    public List<Punto> puntos() {
        return puntos;
    }

    public Collection<String> nombres() {
        return indices.keySet();
    }

    /** Cada calle escrita, una sola vez y como pareja de puntos. */
    public List<Punto[]> tramos() {
        List<Punto[]> tramos = new ArrayList<>();
        for (int a = 0; a < vecinos.length; a++) {
            for (int b : vecinos[a]) {
                if (a < b && !agregados.contains(clave(a, b))) {
                    tramos.add(new Punto[] {puntos.get(a), puntos.get(b)});
                }
            }
        }
        return tramos;
    }

    /** La ruta más corta, o null si no hay camino. Se calcula una vez y se guarda. */
    public Ruta ruta(String desde, String hasta) {
        Integer a = indices.get(desde);
        Integer b = indices.get(hasta);
        if (a == null || b == null) {
            return null;
        }
        long clave = clave(a, b);
        Ruta ruta = rutas.get(clave);
        if (ruta == null && !rutas.containsKey(clave)) {
            ruta = buscar(a, b);
            rutas.put(clave, ruta);
        }
        return ruta;
    }

    private Ruta buscar(int desde, int hasta) {
        int[] previo = arboles.computeIfAbsent(desde, this::arbolDesde);
        if (desde != hasta && previo[hasta] < 0) {
            return null;
        }
        List<Punto> recorrido = new ArrayList<>();
        List<Double> medidas = new ArrayList<>();
        for (int i = hasta; i != desde; i = previo[i]) {
            recorrido.add(puntos.get(i));
            medidas.add(ancho(previo[i], i));
        }
        recorrido.add(puntos.get(desde));
        return new Ruta(recorrido.reversed(), medidas.reversed());
    }

    /** Dijkstra: para cada punto, cuál es el anterior en la ruta más corta desde el origen. */
    private int[] arbolDesde(int origen) {
        record Paso(int punto, double distancia) {
        }
        int[] previo = new int[puntos.size()];
        Arrays.fill(previo, -1);
        double[] mejor = new double[puntos.size()];
        Arrays.fill(mejor, Double.POSITIVE_INFINITY);
        mejor[origen] = 0;
        var cola = new PriorityQueue<Paso>((p, q) -> Double.compare(p.distancia, q.distancia));
        cola.add(new Paso(origen, 0));
        while (!cola.isEmpty()) {
            Paso paso = cola.poll();
            if (paso.distancia > mejor[paso.punto]) {
                continue;
            }
            for (int vecino : vecinos[paso.punto]) {
                double distancia = paso.distancia + puntos.get(paso.punto).distancia(puntos.get(vecino));
                if (distancia < mejor[vecino]) {
                    mejor[vecino] = distancia;
                    previo[vecino] = paso.punto;
                    cola.add(new Paso(vecino, distancia));
                }
            }
        }
        return previo;
    }

    /** El punto más cercano de ese mundo dentro de la distancia dada, o null. */
    public Punto cercano(String mundo, double x, double y, double z, double distancia) {
        Punto mejor = null;
        double menor = distancia * distancia;
        for (Punto punto : puntos) {
            if (punto.mundo().equals(mundo)) {
                double dx = punto.x() - x;
                double dy = punto.y() - y;
                double dz = punto.z() - z;
                double cuadrado = dx * dx + dy * dy + dz * dz;
                if (cuadrado <= menor) {
                    menor = cuadrado;
                    mejor = punto;
                }
            }
        }
        return mejor;
    }
}
