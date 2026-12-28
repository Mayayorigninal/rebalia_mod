package rebalia.mod.mente;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Cómo es alguien. Lo que su archivo no dice sale de una semilla, así que siempre es la misma persona. A todos se les notan
 * al menos dos cosas: un vecino sin nada que lo distinga no se recuerda.
 */
public final class Caracter {
    private static final Rasgo[] RASGOS = Rasgo.values();
    private static final int NOTABLES = 2;
    private static final double SE_APARTA = 17;

    private final int[] valores;
    private final Set<Importa> importa;

    private Caracter(int[] valores, Collection<Importa> importa) {
        this.valores = valores;
        this.importa = importa.isEmpty() ? EnumSet.noneOf(Importa.class) : EnumSet.copyOf(importa);
    }

    /** Como estaba guardado. */
    public static Caracter de(List<Integer> valores, Collection<Importa> importa) {
        int[] suyos = new int[RASGOS.length];
        for (int i = 0; i < suyos.length; i++) {
            suyos[i] = i < valores.size() ? valores.get(i) : 50;
        }
        return new Caracter(suyos, importa);
    }

    /**
     * @param escrito lo que dice su archivo; manda sobre lo demás
     * @param padres  vacío, uno o dos: los hijos se les parecen
     */
    public static Caracter nuevo(Random azar, Map<Rasgo, Integer> escrito, Collection<Importa> importa, List<Caracter> padres) {
        int[] valores = new int[RASGOS.length];
        for (Rasgo rasgo : RASGOS) {
            double base = padres.isEmpty() ? 50 : padres.stream().mapToInt(uno -> uno.de(rasgo)).average().orElse(50) * 0.6 + 20;
            double propio = base + azar.nextGaussian() * SE_APARTA;
            valores[rasgo.ordinal()] = escrito.getOrDefault(rasgo, (int) Math.max(5, Math.min(95, propio)));
        }
        List<Rasgo> libres = new ArrayList<>(List.of(RASGOS));
        libres.removeIf(rasgo -> escrito.containsKey(rasgo) || seNota(valores[rasgo.ordinal()]));
        libres.sort((a, b) -> Math.abs(valores[b.ordinal()] - 50) - Math.abs(valores[a.ordinal()] - 50));
        for (int faltan = NOTABLES - (RASGOS.length - libres.size() - normales(escrito)); faltan > 0 && !libres.isEmpty(); faltan--) {
            int cual = libres.removeFirst().ordinal();
            valores[cual] = valores[cual] >= 50 ? Rasgo.ALTO + azar.nextInt(16) : Rasgo.BAJO - azar.nextInt(16);
        }
        Set<Importa> suyo = EnumSet.noneOf(Importa.class);
        suyo.addAll(importa);
        for (int cuantas = 1 + azar.nextInt(2); suyo.size() < cuantas && importa.isEmpty(); ) {
            suyo.add(Importa.values()[azar.nextInt(Importa.values().length)]);
        }
        return new Caracter(valores, suyo);
    }

    /** Los que alguien escribió a propósito como normales. */
    private static int normales(Map<Rasgo, Integer> escrito) {
        return (int) escrito.values().stream().filter(uno -> !seNota(uno)).count();
    }

    private static boolean seNota(int valor) {
        return valor >= Rasgo.ALTO || valor <= Rasgo.BAJO;
    }

    public int de(Rasgo rasgo) {
        return valores[rasgo.ordinal()];
    }

    public boolean alto(Rasgo rasgo) {
        return de(rasgo) >= Rasgo.ALTO;
    }

    public boolean bajo(Rasgo rasgo) {
        return de(rasgo) <= Rasgo.BAJO;
    }

    public boolean leImporta(Importa que) {
        return importa.contains(que);
    }

    public Set<Importa> importa() {
        return Set.copyOf(importa);
    }

    public List<Integer> valores() {
        return Arrays.stream(valores).boxed().toList();
    }

    /** De 0.4 a 1.6: cuánto más siente algo quien tiene ese rasgo. */
    double fuerza(Rasgo rasgo) {
        return 0.4 + de(rasgo) * 0.012;
    }

    /** El mismo, con lo que diga su archivo encima. */
    Caracter con(Map<Rasgo, Integer> escrito, Set<Importa> loQueLeImporta) {
        int[] nuevos = valores.clone();
        escrito.forEach((rasgo, valor) -> nuevos[rasgo.ordinal()] = valor);
        return new Caracter(nuevos, loQueLeImporta.isEmpty() ? importa : loQueLeImporta);
    }

    /** Un golpe muy fuerte deja huella para siempre. Devuelve otro, o este mismo si ya no cabe más. */
    Caracter cambiado(Rasgo rasgo, int cuanto) {
        int[] nuevos = valores.clone();
        nuevos[rasgo.ordinal()] = Math.max(5, Math.min(95, nuevos[rasgo.ordinal()] + cuanto));
        return new Caracter(nuevos, importa);
    }

    /** «Tiene mal genio y se preocupa por todo»: lo que más se le nota. */
    public String descripcion() {
        List<Rasgo> notables = new ArrayList<>(List.of(RASGOS));
        notables.removeIf(rasgo -> !seNota(de(rasgo)));
        notables.sort((a, b) -> Math.abs(de(b) - 50) - Math.abs(de(a) - 50));
        List<String> frases = notables.stream().limit(3).map(rasgo -> rasgo.frase(alto(rasgo))).toList();
        return switch (frases.size()) {
            case 0 -> "es como cualquiera";
            case 1 -> frases.getFirst();
            case 2 -> frases.get(0) + " y " + frases.get(1);
            default -> frases.get(0) + ", " + frases.get(1) + " y " + frases.get(2);
        };
    }

    /** Lo que más valora, para contarlo. */
    public String loQueLeImporta() {
        return importa.stream().map(Importa::frase).reduce((a, b) -> a + " y " + b).orElse("nada en especial");
    }
}
