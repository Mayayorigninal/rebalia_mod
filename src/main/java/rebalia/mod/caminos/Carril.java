package rebalia.mod.caminos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import rebalia.mod.caminos.Calzada.Franja;
import rebalia.mod.caminos.Trazo.Huella;
import rebalia.mod.datos.Caminos;
import rebalia.mod.datos.Punto;

/**
 * Reconoce que lo que se acaba de caminar no es una calle nueva sino otro carril de una que ya estaba.
 *
 * @param pisados por qué tramos de la calle pasó, y a cuántos bloques de su centro
 */
record Carril(Map<Tramo, Double> pisados) {
    /** Cuánto de lo caminado debe ir junto a la calle para que sea la misma. */
    private static final double PARTE = 0.6;
    /** Qué tan lejos de la orilla ya medida puede ir el carril nuevo. */
    private static final double HOLGURA = 3;
    /** Se cuentan como el mismo rumbo dos líneas que se separan menos que esto. */
    private static final double MISMO_RUMBO = Math.cos(Math.toRadians(25));
    private static final int VENTANA = 4;

    /** Dos puntos seguidos de una calle. */
    record Tramo(Punto a, Punto b, double ancho) {
        double largo() {
            return Math.hypot(b.x() - a.x(), b.z() - a.z());
        }

        /** Qué parte del tramo queda junto a ese lugar: 0 en «a» y 1 en «b». */
        double parte(double x, double z) {
            double largo = largo();
            return ((x - a.x()) * (b.x() - a.x()) + (z - a.z()) * (b.z() - a.z())) / (largo * largo);
        }

        /** A cuántos bloques de la línea queda, hacia la derecha de quien va de «a» a «b». */
        double aLaDerecha(double x, double z) {
            return (-(x - a.x()) * (b.z() - a.z()) + (z - a.z()) * (b.x() - a.x())) / largo();
        }

        double altura(double parte) {
            return a.y() + (b.y() - a.y()) * parte;
        }

        /** Dos lugares sobre el tramo, corridos hacia la derecha. */
        Huella aEsaAltura(double parte, double corrido) {
            return new Huella(null, a.x() + (b.x() - a.x()) * parte - (b.z() - a.z()) / largo() * corrido, altura(parte),
                    a.z() + (b.z() - a.z()) * parte + (b.x() - a.x()) / largo() * corrido, false);
        }
    }

    static List<Tramo> tramos(Caminos caminos, String mundo) {
        return caminos.tramos().stream().filter(uno -> uno[0].mundo().equals(mundo))
                .map(uno -> new Tramo(uno[0], uno[1], caminos.ancho(uno[0].nombre(), uno[1].nombre())))
                .filter(tramo -> tramo.largo() > 0.5).toList();
    }

    /** De qué calle son carril esas huellas, o null si son una calle nueva. */
    static Carril de(List<Huella> huellas, List<Tramo> tramos, Suelo suelo) {
        Map<Tramo, List<Double>> lados = new HashMap<>();
        double junto = 0;
        double total = 0;
        for (int i = 1; i < huellas.size(); i++) {
            Huella huella = huellas.get(i);
            Huella antes = huellas.get(Math.max(0, i - VENTANA));
            Huella despues = huellas.get(Math.min(huellas.size() - 1, i + VENTANA));
            double paso = Math.hypot(huella.x() - huellas.get(i - 1).x(), huella.z() - huellas.get(i - 1).z());
            total += paso;
            Tramo tramo = tramoJunto(huella, despues.x() - antes.x(), despues.z() - antes.z(), tramos);
            if (tramo != null) {
                junto += paso;
                lados.computeIfAbsent(tramo, nuevo -> new ArrayList<>()).add(tramo.aLaDerecha(huella.x(), huella.z()));
            }
        }
        if (total < 1 || junto / total < PARTE) {
            return null;
        }
        Map<Tramo, Double> pisados = new HashMap<>();
        lados.forEach((tramo, suyos) -> {
            double lado = Calzada.mediana(suyos);
            // Unos pasos al doblar no bastan. Y una pared en medio dice que son dos calles.
            if (suyos.size() * 0.3 > tramo.largo() * 0.25 && seCruza(tramo, lado, suelo)) {
                pisados.put(tramo, lado);
            }
        });
        return pisados.isEmpty() ? null : new Carril(pisados);
    }

    private static Tramo tramoJunto(Huella huella, double rumboX, double rumboZ, List<Tramo> tramos) {
        double rumbo = Math.hypot(rumboX, rumboZ);
        Tramo mejor = null;
        double menor = Double.MAX_VALUE;
        for (Tramo tramo : tramos) {
            double parte = tramo.parte(huella.x(), huella.z());
            double lejos = Math.abs(tramo.aLaDerecha(huella.x(), huella.z()));
            double fuera = Math.max(0, Math.max(-parte, parte - 1)) * tramo.largo();
            double coseno = rumbo < 1e-6 ? 1 : Math.abs(rumboX * (tramo.b.x() - tramo.a.x())
                    + rumboZ * (tramo.b.z() - tramo.a.z())) / rumbo / tramo.largo();
            if (fuera < 1.5 && coseno > MISMO_RUMBO && lejos < Math.max(tramo.ancho, 1) / 2 + HOLGURA && lejos + fuera < menor
                    && Math.abs(tramo.altura(Math.clamp(parte, 0, 1)) - huella.y()) < 2) {
                menor = lejos + fuera;
                mejor = tramo;
            }
        }
        return mejor;
    }

    private static boolean seCruza(Tramo tramo, double lado, Suelo suelo) {
        int libres = 0;
        for (int i = 1; i <= 3; i++) {
            libres += suelo.seCamina(tramo.aEsaAltura(i / 4.0, 0), tramo.aEsaAltura(i / 4.0, lado)) ? 1 : 0;
        }
        return libres >= 2;
    }

    /** Las orillas de ese tramo contando lo que ya medía y el carril nuevo. */
    Franja orillas(Tramo tramo, Calzada calzada) {
        double lado = pisados.get(tramo);
        Franja nueva = calzada.medir(tramo.aEsaAltura(0, lado), tramo.aEsaAltura(1, lado));
        Franja carril = nueva == null ? new Franja(lado - 0.5, lado + 0.5) : nueva.mover(lado);
        double medio = Math.max(tramo.ancho, 1) / 2;
        return carril.con(calzada.medir(tramo.aEsaAltura(0, 0), tramo.aEsaAltura(1, 0))).con(new Franja(-medio, medio));
    }

    /**
     * Los tramos en el orden en que se caminan. Donde se juntan más de dos empieza otra fila.
     *
     * @return cada fila es una lista de puntos seguidos
     */
    List<List<Punto>> filas() {
        Map<Punto, List<Punto>> vecinos = new HashMap<>();
        Set<Tramo> tramos = pisados.keySet();
        for (Tramo tramo : tramos) {
            vecinos.computeIfAbsent(tramo.a, nuevo -> new ArrayList<>()).add(tramo.b);
            vecinos.computeIfAbsent(tramo.b, nuevo -> new ArrayList<>()).add(tramo.a);
        }
        List<List<Punto>> filas = new ArrayList<>();
        List<Punto> salidas = new ArrayList<>(vecinos.keySet().stream().filter(uno -> vecinos.get(uno).size() != 2).toList());
        Set<Punto> cortes = Set.copyOf(salidas);
        // Al final, los que quedan en círculo.
        salidas.addAll(vecinos.keySet());
        for (Punto salida : salidas) {
            while (!vecinos.get(salida).isEmpty()) {
                List<Punto> fila = new ArrayList<>(List.of(salida));
                do {
                    Punto aqui = fila.getLast();
                    Punto sigue = vecinos.get(aqui).removeFirst();
                    vecinos.get(sigue).remove(aqui);
                    fila.add(sigue);
                } while (!cortes.contains(fila.getLast()) && !vecinos.get(fila.getLast()).isEmpty());
                filas.add(fila);
            }
        }
        return filas;
    }

    Tramo entre(Punto a, Punto b) {
        return pisados.keySet().stream().filter(tramo -> tramo.a.equals(a) && tramo.b.equals(b)
                || tramo.a.equals(b) && tramo.b.equals(a)).findFirst().orElseThrow();
    }
}
