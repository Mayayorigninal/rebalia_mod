package rebalia.mod.mente;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

/**
 * Lo que una persona es, siente y recuerda. Vive en el mundo y no en su cuerpo, que aparece y desaparece. Lo que se apaga
 * con el tiempo no se actualiza: se calcula al leerlo, desde la fecha en que pasó.
 */
public final class Mente {
    /** Lo que cabe en la memoria. Lo más débil se olvida primero. */
    private static final int CABEN = 24;
    /** Con menos que esto ya no se siente, y ya no se recuerda. */
    static final double SE_SIENTE = 12;
    private static final double SE_OLVIDA = 6;
    /** Días en que lo mismo cuenta como otra vez. */
    private static final double OTRA_VEZ = 3;
    public static final double CRISIS = 700;
    private static final double ESTRES_MAXIMO = 1000;

    final String persona;
    Caracter caracter;
    final List<Vivencia> vivencias = new ArrayList<>();
    final Map<String, Lazo> lazos = new TreeMap<>();
    final EnumMap<Necesidad, Long> satisfecha = new EnumMap<>(Necesidad.class);
    /** Las noticias que conoce y quién se las contó, o "" si lo vio. */
    final Map<Integer, String> noticias = new TreeMap<>();
    /** Lo que ya le contó a cada jugador, como «12@uuid». */
    final Set<String> contadas = new HashSet<>();
    final List<Cambio> cambios = new ArrayList<>();
    double estres;
    /** Días seguidos en crisis sin que nadie lo consuele. */
    int enCrisis;
    /** Si hoy le pasó algo malo, para que hoy no se recupere igual. */
    boolean malDia;

    public Mente(String persona, Caracter caracter) {
        this.persona = persona;
        this.caracter = caracter;
    }

    public String persona() {
        return persona;
    }

    public Caracter caracter() {
        return caracter;
    }

    public List<Vivencia> vivencias() {
        return Collections.unmodifiableList(vivencias);
    }

    public Map<String, Lazo> lazos() {
        return Collections.unmodifiableMap(lazos);
    }

    public List<Cambio> cambios() {
        return Collections.unmodifiableList(cambios);
    }

    public double estres() {
        return estres;
    }

    public boolean estaEnCrisis() {
        return estres >= CRISIS;
    }

    public int diasEnCrisis() {
        return enCrisis;
    }

    public double aprecio(String otra, Calendario calendario) {
        Lazo lazo = lazos.get(otra);
        return lazo == null ? 0 : lazo.aprecio(calendario.de(otra));
    }

    // ---- Sentir ----

    /**
     * Le pasa algo, lo ve o se lo cuentan.
     *
     * @param factor cuánto de su fuerza le llega
     * @return lo que quedó en su memoria, o null si ni lo notó
     */
    Vivencia sentir(Hecho hecho, String quien, String victima, Vivencia.Via via, double factor, Calendario calendario, Random azar) {
        Hecho.Causa causa = null;
        double mayor = 0;
        for (Hecho.Causa una : hecho.emociones()) {
            double cuanto = una.en(caracter) * (0.85 + azar.nextDouble() * 0.3);
            if (cuanto > mayor) {
                mayor = cuanto;
                causa = una;
            }
        }
        double fuerza = hecho.fuerza() * factor * Math.max(0.4, Math.min(1.8, mayor))
                * (hecho.toca().stream().anyMatch(caracter::leImporta) ? 1.3 : 1);
        long ahora = calendario.de(quien);
        Vivencia antes = null;
        for (Vivencia una : vivencias) {
            if (una.esLoMismo(hecho.id(), quien, via) && ahora - una.cuando() < OTRA_VEZ * Calendario.DIA) {
                antes = una;
            }
        }
        if (antes != null && hecho.cansa()) {
            fuerza /= 1 + antes.veces();
        }
        if (quien != null && !quien.equals(persona) && hecho.aprecio() != 0) {
            querer(quien, hecho.aprecio() * factor * deSuModo(hecho.aprecio()) / (antes != null && hecho.cansa() ? 1 + antes.veces() : 1), calendario);
        }
        if (hecho.perdona() > 0 && quien != null) {
            vivencias.replaceAll(una -> quien.equals(una.quien()) && !una.emocion().esBuena() ? una.perdonada(1 - hecho.perdona()) : una);
        }
        if (causa == null || fuerza < SE_OLVIDA) {
            return null;
        }
        Vivencia nueva;
        if (antes == null) {
            nueva = new Vivencia(hecho.id(), quien, victima, via, causa.emocion(), Math.min(100, fuerza), ahora, 1);
        } else {
            double queda = intensidad(antes, ahora);
            nueva = antes.otraVez(Math.min(100, hecho.cansa() ? Math.max(queda, fuerza) : queda * 0.5 + fuerza), causa.emocion(), ahora);
            vivencias.remove(antes);
        }
        vivencias.add(nueva);
        if (causa.emocion().esBuena()) {
            estres = Math.max(0, estres - fuerza * 0.6);
        } else {
            estres = Math.min(ESTRES_MAXIMO, estres + fuerza * (2 - caracter.de(Rasgo.TEMPLE) * 0.012));
            malDia |= fuerza >= SE_SIENTE;
        }
        return nueva;
    }

    /** Quien es bueno perdona más, y quien es orgulloso menos. */
    private double deSuModo(double aprecio) {
        return aprecio > 0 ? 0.6 + caracter.fuerza(Rasgo.BONDAD) * 0.4
                : 0.5 + caracter.fuerza(Rasgo.ORGULLO) * 0.4 + (2 - caracter.fuerza(Rasgo.BONDAD)) * 0.1;
    }

    /** Cambia lo que siente por alguien. */
    void querer(String otra, double cuanto, Calendario calendario) {
        long ahora = calendario.de(otra);
        lazos.put(otra, lazos.getOrDefault(otra, new Lazo(0, 0, null, ahora)).mover(cuanto, ahora));
    }

    void satisfacer(Necesidad cual, Calendario calendario) {
        satisfecha.put(cual, calendario.ahora());
    }

    public double nivel(Necesidad cual, Calendario calendario) {
        long hace = calendario.ahora() - satisfecha.getOrDefault(cual, calendario.ahora());
        satisfecha.putIfAbsent(cual, calendario.ahora());
        return cual.nivel(caracter, (double) hace / Calendario.DIA);
    }

    // ---- Lo que siente ahora ----

    private static double intensidad(Vivencia una, long ahora) {
        return una.fuerza() * Math.pow(0.5, (double) (ahora - una.cuando()) / Calendario.DIA / una.emocion().dias());
    }

    /** Qué tanto se acuerda todavía. */
    double recuerda(Vivencia una, Map<String, Hecho> hechos, Calendario calendario) {
        Hecho hecho = hechos.get(una.hecho());
        return hecho == null ? 0
                : una.fuerza() * Math.pow(0.5, (double) (calendario.de(una.quien()) - una.cuando()) / Calendario.DIA / hecho.dura());
    }

    /** Lo que más siente en este momento, o null si está como siempre. */
    public Vivencia sentimiento(Calendario calendario) {
        return vivencias.stream().filter(una -> intensidad(una, calendario.de(una.quien())) >= SE_SIENTE)
                .max(Comparator.comparingDouble(una -> intensidad(una, calendario.de(una.quien())))).orElse(null);
    }

    public double intensidad(Vivencia una, Calendario calendario) {
        return intensidad(una, calendario.de(una.quien()));
    }

    /** De -100 a 100. Lo más fuerte pesa entero, lo que sigue la mitad, y así, para que no se sature con cosas chicas. */
    public double animo(Calendario calendario) {
        double[] total = new double[2];
        for (boolean buena : new boolean[] {true, false}) {
            double peso = 1;
            for (double cuanto : vivencias.stream().filter(una -> una.emocion().esBuena() == buena)
                    .map(una -> intensidad(una, calendario.de(una.quien()))).sorted(Comparator.reverseOrder()).limit(5).toList()) {
                total[buena ? 0 : 1] += cuanto * peso;
                peso /= 2;
            }
        }
        return Math.max(-100, Math.min(100, total[0] - total[1] - estres / 20));
    }

    /** Olvida lo que ya casi no recuerda y, si no cabe todo, lo más débil. */
    void ordenar(Map<String, Hecho> hechos, Calendario calendario) {
        vivencias.removeIf(una -> recuerda(una, hechos, calendario) < SE_OLVIDA);
        while (vivencias.size() > CABEN) {
            vivencias.remove(vivencias.stream().min(Comparator.comparingDouble(una -> recuerda(una, hechos, calendario))).orElseThrow());
        }
    }
}
