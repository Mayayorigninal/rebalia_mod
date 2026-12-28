package rebalia.mod.mente;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.ToIntFunction;

/**
 * Cómo es alguien. Lo que su archivo no dice sale de una semilla, así que siempre es la misma persona. A todos se les notan
 * al menos dos cosas: un vecino sin nada que lo distinga no se recuerda.
 */
public final class Caracter {
    private static final Rasgo[] RASGOS = Rasgo.values();
    private static final int NOTABLES = 2;
    private static final double SE_APARTA = 17;

    private final int[] rasgos;
    /** Lo que le importa, de 0 a 100. Lo que no esté le da igual: es 50. */
    private final Map<String, Integer> valores;

    private Caracter(int[] rasgos, Map<String, Integer> valores) {
        this.rasgos = rasgos;
        this.valores = new TreeMap<>(valores);
    }

    /** Como estaba guardado. */
    static Caracter de(List<Integer> rasgos, Map<String, Integer> valores) {
        int[] suyos = new int[RASGOS.length];
        for (int i = 0; i < suyos.length; i++) {
            suyos[i] = i < rasgos.size() ? rasgos.get(i) : 50;
        }
        return new Caracter(suyos, valores);
    }

    /**
     * @param escrito  lo que dice su archivo; manda sobre lo demás
     * @param leImporta lo mismo, de sus valores
     * @param existen  todos los valores que hay
     * @param padres   vacío, uno o dos: los hijos se les parecen
     */
    public static Caracter nuevo(Random azar, Map<Rasgo, Integer> escrito, Map<String, Integer> leImporta, Collection<String> existen, List<Caracter> padres) {
        int[] rasgos = new int[RASGOS.length];
        for (Rasgo rasgo : RASGOS) {
            int propio = alAzar(azar, padres, uno -> uno.de(rasgo));
            rasgos[rasgo.ordinal()] = escrito.getOrDefault(rasgo, propio);
        }
        List<Rasgo> libres = new ArrayList<>(List.of(RASGOS));
        libres.removeIf(rasgo -> escrito.containsKey(rasgo) || seNota(rasgos[rasgo.ordinal()]));
        libres.sort((a, b) -> Math.abs(rasgos[b.ordinal()] - 50) - Math.abs(rasgos[a.ordinal()] - 50));
        for (int faltan = NOTABLES - (RASGOS.length - libres.size() - normales(escrito)); faltan > 0 && !libres.isEmpty(); faltan--) {
            int cual = libres.removeFirst().ordinal();
            rasgos[cual] = rasgos[cual] >= 50 ? Rasgo.ALTO + azar.nextInt(16) : Rasgo.BAJO - azar.nextInt(16);
        }
        Map<String, Integer> valores = new TreeMap<>();
        for (String valor : new TreeSet<>(existen)) {
            int propio = alAzar(azar, padres, uno -> uno.valor(valor));
            valores.put(valor, leImporta.getOrDefault(valor, propio));
        }
        // A todos les importa algo.
        if (leImporta.isEmpty() && !valores.isEmpty() && valores.values().stream().noneMatch(uno -> uno >= Rasgo.ALTO)) {
            valores.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().setValue(Rasgo.ALTO + azar.nextInt(16));
        }
        valores.putAll(leImporta);
        return new Caracter(rasgos, valores);
    }

    private static int alAzar(Random azar, List<Caracter> padres, ToIntFunction<Caracter> cual) {
        double base = padres.isEmpty() ? 50 : padres.stream().mapToInt(cual).average().orElse(50) * 0.6 + 20;
        return (int) Math.max(5, Math.min(95, base + azar.nextGaussian() * SE_APARTA));
    }

    /** Los que alguien escribió a propósito como normales. */
    private static int normales(Map<Rasgo, Integer> escrito) {
        return (int) escrito.values().stream().filter(uno -> !seNota(uno)).count();
    }

    private static boolean seNota(int valor) {
        return valor >= Rasgo.ALTO || valor <= Rasgo.BAJO;
    }

    public int de(Rasgo rasgo) {
        return rasgos[rasgo.ordinal()];
    }

    /** Qué tanto le importa, de 0 a 100. */
    public int valor(String cual) {
        return valores.getOrDefault(cual, 50);
    }

    public boolean alto(Rasgo rasgo) {
        return de(rasgo) >= Rasgo.ALTO;
    }

    public boolean bajo(Rasgo rasgo) {
        return de(rasgo) <= Rasgo.BAJO;
    }

    List<Integer> rasgos() {
        return Arrays.stream(rasgos).boxed().toList();
    }

    public Map<String, Integer> valores() {
        return Collections.unmodifiableMap(valores);
    }

    /** De 0.4 a 1.6: cuánto más siente algo quien tiene ese rasgo. */
    double fuerza(Rasgo rasgo) {
        return 0.4 + de(rasgo) * 0.012;
    }

    /** De -1 a 1, con 0 en lo normal. */
    double inclina(Rasgo rasgo) {
        return (de(rasgo) - 50) / 50.0;
    }

    /** De -1 a 1: si algo así lo aprueba o lo reprueba. */
    double inclina(String valor) {
        return (valor(valor) - 50) / 50.0;
    }

    /** El mismo, con lo que diga su archivo encima. */
    Caracter con(Map<Rasgo, Integer> escrito, Map<String, Integer> leImporta) {
        int[] nuevos = rasgos.clone();
        escrito.forEach((rasgo, valor) -> nuevos[rasgo.ordinal()] = valor);
        var suyos = new Caracter(nuevos, valores);
        suyos.valores.putAll(leImporta);
        return suyos;
    }

    /** El mismo, con lo que le suma pertenecer a esos grupos. */
    Caracter mas(List<Capa> capas) {
        var suyo = new Caracter(rasgos.clone(), valores);
        for (Capa capa : capas) {
            capa.rasgos().forEach((rasgo, cuanto) -> suyo.rasgos[rasgo.ordinal()] = aLaEscala(suyo.de(rasgo) + cuanto));
            capa.valores().forEach((valor, cuanto) -> suyo.valores.put(valor, aLaEscala(suyo.valor(valor) + cuanto)));
        }
        return suyo;
    }

    private static int aLaEscala(double cuanto) {
        return (int) Math.round(Math.max(0, Math.min(100, cuanto)));
    }

    /** Un golpe muy fuerte deja huella para siempre. Devuelve otro, o este mismo si ya no cabe más. */
    Caracter cambiado(Rasgo rasgo, int cuanto) {
        int[] nuevos = rasgos.clone();
        nuevos[rasgo.ordinal()] = Math.max(5, Math.min(95, nuevos[rasgo.ordinal()] + cuanto));
        return new Caracter(nuevos, valores);
    }

    /** «Tiene mal genio y se preocupa por todo»: lo que más se le nota. */
    public String descripcion() {
        List<String> frases = notables().stream().map(rasgo -> rasgo.frase(alto(rasgo))).toList();
        return switch (frases.size()) {
            case 0 -> "es como cualquiera";
            case 1 -> frases.getFirst();
            case 2 -> frases.get(0) + " y " + frases.get(1);
            default -> frases.get(0) + ", " + frases.get(1) + " y " + frases.get(2);
        };
    }

    /** Hasta tres, primero lo que más se le nota. */
    private List<Rasgo> notables() {
        return Arrays.stream(RASGOS).filter(rasgo -> seNota(de(rasgo)))
                .sorted((a, b) -> Math.abs(de(b) - 50) - Math.abs(de(a) - 50)).limit(3).toList();
    }

    /** «Valiente, enojona», para una etiqueta. */
    String enCorto(boolean mujer) {
        String todas = String.join(", ", notables().stream().map(rasgo -> rasgo.palabra(alto(rasgo), mujer)).toList());
        return todas.isEmpty() ? "Como cualquiera" : Character.toUpperCase(todas.charAt(0)) + todas.substring(1);
    }

    /** Lo mismo explicado, un renglón por cosa, y lo que más le importa. */
    List<String> loQueSeNota(String leImporta) {
        List<String> todas = new ArrayList<>(notables().stream().map(rasgo -> rasgo.frase(alto(rasgo)))
                .map(frase -> Character.toUpperCase(frase.charAt(0)) + frase.substring(1)).toList());
        todas.add("Le importa: " + leImporta);
        return todas;
    }

    /** Lo que más valora, hasta dos. */
    List<String> loMasImportante() {
        return valores.entrySet().stream().filter(par -> par.getValue() >= Rasgo.ALTO)
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(2).map(Map.Entry::getKey).toList();
    }
}
