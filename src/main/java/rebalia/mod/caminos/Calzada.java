package rebalia.mod.caminos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import rebalia.mod.caminos.Trazo.Huella;
import rebalia.mod.datos.Calle;

/**
 * Cuánto mide una calle y por dónde va su centro. Basta caminarla una vez, aunque sea por una orilla: a los dos
 * lados de lo caminado se busca hasta dónde sigue el mismo suelo.
 */
final class Calzada {
    /** Hasta dónde se busca la orilla. Si no aparece por ningún lado, es campo abierto y no una calle. */
    private static final double ALCANCE = 8;
    private static final double PASO = 0.25;
    private static final double ENTRE_MEDIDAS = 2;
    /** La banqueta que está más alta que esto ya no es parte de la calle. */
    private static final double BANQUETA = 0.6;
    /** Una calle más angosta que esto se camina por el centro, así que no hace falta anotar su ancho. */
    private static final double ANGOSTA = 2.5;
    /** Si el centro está a menos de esto de lo caminado, no se corrige. */
    private static final double SE_NOTA = 0.4;

    /** Las dos orillas, en bloques hacia la derecha de una línea. La de la izquierda es negativa. */
    record Franja(double izquierda, double derecha) {
        double ancho() {
            return Math.min(derecha - izquierda, Calle.ANCHO_MAXIMO);
        }

        double centro() {
            return (izquierda + derecha) / 2;
        }

        Franja con(Franja otra) {
            return otra == null ? this : new Franja(Math.min(izquierda, otra.izquierda), Math.max(derecha, otra.derecha));
        }

        Franja mover(double cuanto) {
            return new Franja(izquierda + cuanto, derecha + cuanto);
        }

        /** Lo que hay a los dos lados sin cambiar el centro. */
        private Franja pareja() {
            double lado = Math.max(0, Math.min(-izquierda, derecha));
            return new Franja(-lado, lado);
        }
    }

    /** Lo que quedó entre dos puntos que iban seguidos: los mismos dos, y quizá otros en medio. */
    record Tramo(List<Huella> puntos, double ancho) {
        double largo() {
            double largo = 0;
            for (int i = 1; i < puntos.size(); i++) {
                Huella a = puntos.get(i - 1);
                largo += a.distancia(puntos.get(i).x(), puntos.get(i).y(), puntos.get(i).z());
            }
            return largo;
        }
    }

    private final Suelo suelo;
    private final Set<String> pisados = new HashSet<>();

    /** @param huellas lo que se pisó al caminarla: de esos bloques está hecha */
    Calzada(Suelo suelo, List<Huella> huellas) {
        this.suelo = suelo;
        pisar(huellas);
    }

    void pisar(List<Huella> huellas) {
        Map<String, Integer> veces = new HashMap<>();
        huellas.forEach(huella -> veces.merge(suelo.bloque(huella.x(), huella.y(), huella.z()), 1, Integer::sum));
        // Un paso en el pasto no lo vuelve parte de la calle.
        veces.forEach((bloque, cuantas) -> {
            if (cuantas >= huellas.size() * 0.04) {
                pisados.add(bloque);
            }
        });
    }

    /** Las orillas entre dos lugares, o null si no es una calle: un cuarto, un pasillo con techo o campo abierto. */
    Franja medir(Huella a, Huella b) {
        double largo = Math.hypot(b.x() - a.x(), b.z() - a.z());
        if (largo < 1) {
            return null;
        }
        double derechaX = -(b.z() - a.z()) / largo;
        double derechaZ = (b.x() - a.x()) / largo;
        List<Double> izquierdas = new ArrayList<>();
        List<Double> derechas = new ArrayList<>();
        int cuantas = Math.max(1, (int) (largo / ENTRE_MEDIDAS));
        for (int i = 0; i < cuantas; i++) {
            double parte = (i + 0.5) / cuantas;
            double x = a.x() + (b.x() - a.x()) * parte;
            double z = a.z() + (b.z() - a.z()) * parte;
            double y = suelo.altura(x, z, a.y() + (b.y() - a.y()) * parte);
            if (!Double.isNaN(y) && !suelo.cubierto(x, y, z)) {
                izquierdas.add(hastaLaOrilla(x, y, z, -derechaX, -derechaZ));
                derechas.add(hastaLaOrilla(x, y, z, derechaX, derechaZ));
            }
        }
        if (izquierdas.size() * 2 <= cuantas) {
            return null;
        }
        double izquierda = mediana(izquierdas);
        double derecha = mediana(derechas);
        if (izquierda >= ALCANCE && derecha >= ALCANCE) {
            return null;
        }
        // Si de un lado sigue y sigue, por ahí no hay orilla: solo se confía en la otra.
        double menor = Math.min(izquierda, derecha);
        return Math.max(izquierda, derecha) >= ALCANCE ? new Franja(-menor, menor) : new Franja(-izquierda, derecha);
    }

    private double hastaLaOrilla(double x, double y, double z, double haciaX, double haciaZ) {
        double llega = 0;
        double altura = y;
        for (double lejos = PASO; lejos <= ALCANCE; lejos += PASO) {
            double otra = suelo.altura(x + haciaX * lejos, z + haciaZ * lejos, altura);
            if (Double.isNaN(otra) || Math.abs(otra - altura) > BANQUETA
                    || !pisados.contains(suelo.bloque(x + haciaX * lejos, otra, z + haciaZ * lejos))) {
                return llega == 0 ? 0 : llega + PASO / 2;
            }
            altura = otra;
            llega = lejos;
        }
        return ALCANCE;
    }

    static double mediana(List<Double> valores) {
        List<Double> orden = valores.stream().sorted().toList();
        int medio = orden.size() / 2;
        return orden.size() % 2 == 1 ? orden.get(medio) : (orden.get(medio - 1) + orden.get(medio)) / 2;
    }

    /**
     * Lleva una línea al centro de su calle. Los puntos fijos no se mueven: el camino sale de ellos y toma el centro
     * unos pasos después.
     *
     * @param franjas las orillas entre cada dos puntos seguidos. Null donde no es una calle
     * @return lo que quedó entre cada dos puntos seguidos
     */
    List<Tramo> centrar(List<Huella> puntos, List<Franja> franjas, Predicate<Huella> fijo) {
        List<Tramo> tramos = intentar(puntos, franjas, fijo);
        if (tramos == null) {
            // Por el centro hay algo que estorba, como una fuente. Se queda por donde se caminó.
            tramos = intentar(puntos, franjas.stream().map(una -> una == null ? null : una.pareja()).toList(), fijo);
        }
        if (tramos != null) {
            return tramos;
        }
        List<Tramo> iguales = new ArrayList<>();
        for (int i = 1; i < puntos.size(); i++) {
            iguales.add(new Tramo(puntos.subList(i - 1, i + 1), ancho(franjas.get(i - 1), true)));
        }
        return iguales;
    }

    private List<Tramo> intentar(List<Huella> puntos, List<Franja> franjas, Predicate<Huella> fijo) {
        int cantidad = puntos.size() - 1;
        double[] corrido = new double[cantidad];
        for (int i = 0; i < cantidad; i++) {
            Franja franja = franjas.get(i);
            corrido[i] = franja == null || Math.abs(franja.centro()) < SE_NOTA ? 0 : franja.centro();
        }
        List<Huella> movidos = new ArrayList<>();
        for (int i = 0; i <= cantidad; i++) {
            Huella punto = puntos.get(i);
            movidos.add(fijo.test(punto) ? punto : mover(puntos, corrido, i));
        }
        List<Tramo> tramos = new ArrayList<>();
        for (int i = 0; i < cantidad; i++) {
            Huella a = puntos.get(i);
            Huella b = puntos.get(i + 1);
            List<Huella> suyos = new ArrayList<>(List.of(movidos.get(i)));
            double largo = Math.hypot(b.x() - a.x(), b.z() - a.z());
            double entrada = Math.max(1.5, Math.abs(corrido[i]) * 1.5);
            int enMedio = corrido[i] == 0 ? 0 : (fijo.test(a) ? 1 : 0) + (fijo.test(b) ? 1 : 0);
            boolean cabe = largo > entrada * enMedio + 1;
            if (enMedio > 0 && cabe) {
                if (fijo.test(a)) {
                    suyos.add(alLado(a, b, entrada / largo, corrido[i]));
                }
                if (fijo.test(b)) {
                    suyos.add(alLado(a, b, 1 - entrada / largo, corrido[i]));
                }
            }
            suyos.add(movidos.get(i + 1));
            for (int j = 1; j < suyos.size(); j++) {
                boolean cambio = suyos.size() > 2 || suyos.get(0) != a || suyos.get(1) != b;
                if (suyos.contains(null) || cambio && !suelo.seCamina(suyos.get(j - 1), suyos.get(j))) {
                    return null;
                }
            }
            tramos.add(new Tramo(List.copyOf(suyos), ancho(franjas.get(i), enMedio > 0 && !cabe)));
        }
        return tramos;
    }

    private static double ancho(Franja franja, boolean sinCorregir) {
        double ancho = franja == null ? 0 : (sinCorregir ? franja.pareja() : franja).ancho();
        return ancho < ANGOSTA ? 0 : Math.round(ancho);
    }

    /** Un lugar entre dos puntos, corrido hacia la derecha. Null si ahí no hay suelo. */
    private Huella alLado(Huella a, Huella b, double parte, double corrido) {
        double largo = Math.hypot(b.x() - a.x(), b.z() - a.z());
        return en(null, a.x() + (b.x() - a.x()) * parte - (b.z() - a.z()) / largo * corrido,
                a.y() + (b.y() - a.y()) * parte, a.z() + (b.z() - a.z()) * parte + (b.x() - a.x()) / largo * corrido);
    }

    private Huella en(String nombre, double x, double y, double z) {
        double altura = suelo.altura(x, z, y);
        return Double.isNaN(altura) ? null : new Huella(nombre, x, altura, z, false);
    }

    /** Una esquina va a donde se cruzan los centros de las dos calles que junta. */
    private Huella mover(List<Huella> puntos, double[] corrido, int i) {
        Huella punto = puntos.get(i);
        double[] antes = i == 0 ? null : derecha(puntos.get(i - 1), punto);
        double[] despues = i == corrido.length ? null : derecha(punto, puntos.get(i + 1));
        if (antes == null || despues == null) {
            double[] unica = antes == null ? despues : antes;
            double cuanto = antes == null ? corrido[i] : corrido[i - 1];
            return cuanto == 0 ? punto : en(punto.punto(), punto.x() + unica[0] * cuanto, punto.y(), punto.z() + unica[1] * cuanto);
        }
        double a = corrido[i - 1];
        double b = corrido[i];
        if (a == 0 && b == 0) {
            return punto;
        }
        double cruce = antes[0] * despues[1] - antes[1] * despues[0];
        double x = Math.abs(cruce) < 0.3 ? (antes[0] * a + despues[0] * b) / 2 : (a * despues[1] - b * antes[1]) / cruce;
        double z = Math.abs(cruce) < 0.3 ? (antes[1] * a + despues[1] * b) / 2 : (b * antes[0] - a * despues[0]) / cruce;
        return Math.hypot(x, z) > ALCANCE ? null : en(punto.punto(), punto.x() + x, punto.y(), punto.z() + z);
    }

    private static double[] derecha(Huella a, Huella b) {
        double largo = Math.max(1e-6, Math.hypot(b.x() - a.x(), b.z() - a.z()));
        return new double[] {-(b.z() - a.z()) / largo, (b.x() - a.x()) / largo};
    }

    /** Junta los tramos seguidos que miden casi lo mismo, para escribirlos como una sola calle. */
    static List<Tramo> juntar(List<Tramo> tramos) {
        List<Tramo> juntos = new ArrayList<>();
        for (Tramo tramo : tramos) {
            Tramo ultimo = juntos.isEmpty() ? null : juntos.getLast();
            boolean igual = ultimo != null && (ultimo.ancho == tramo.ancho
                    || ultimo.ancho > 0 && tramo.ancho > 0 && Math.abs(ultimo.ancho - tramo.ancho) <= 1);
            if (!igual) {
                juntos.add(tramo);
                continue;
            }
            List<Huella> puntos = new ArrayList<>(ultimo.puntos);
            puntos.addAll(tramo.puntos.subList(1, tramo.puntos.size()));
            juntos.set(juntos.size() - 1, new Tramo(puntos, ultimo.largo() >= tramo.largo() ? ultimo.ancho : tramo.ancho));
        }
        return juntos;
    }
}
