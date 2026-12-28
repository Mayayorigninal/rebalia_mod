package rebalia.mod.mente;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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
    static final double SE_OLVIDA = 6;
    /** Lo que sabe de lo que pasó en el pueblo, además de lo que recordará toda la vida. */
    private static final int SABE = 24;
    private static final int PARA_SIEMPRE = 8;
    public static final double CRISIS = 700;
    static final double ESTRES_MAXIMO = 1000;

    final String persona;
    /** Como nació, que es lo que se guarda. */
    Caracter propio;
    /** Con lo que le suman su familia y su fe. */
    Caracter caracter;
    /** La persona que da nombre a su familia: es la misma para todos los de ella. */
    String familia;
    /** En qué cree, o null. */
    Fe fe;
    Fe.Devocion devocion = Fe.Devocion.NORMAL;
    Voz voz = Voz.COMUN;
    /** Lo que más quiere, después de «quiero», o null. */
    String anhelo;
    /** Si es mayor de edad. Mientras nadie lo diga, no: de aquí depende con quién se puede coquetear. */
    boolean adulto;
    /** Si alguien lo puede enamorar. */
    boolean romance = true;
    /** Si cuida el orden, como un guardia. */
    boolean autoridad;
    final List<Vivencia> vivencias = new ArrayList<>();
    final Map<String, Lazo> lazos = new TreeMap<>();
    final EnumMap<Necesidad, Long> satisfecha = new EnumMap<>(Necesidad.class);
    /** Lo que cree de cada suceso, por su número. */
    final Map<Integer, Version> versiones = new TreeMap<>();
    /** Qué idea se ha hecho de cada quien, de -100 a 100. Solo la mueve lo importante. */
    final Map<String, Double> ideas = new TreeMap<>();
    final Map<String, Conclusion> conclusiones = new TreeMap<>();
    /** Lo que ya le contó a cada jugador, como «12@uuid». */
    final Set<String> contadas = new HashSet<>();
    /** Lo que le ha dicho a cada jugador. */
    final Map<String, LoDicho> dicho = new TreeMap<>();
    /**
     * Lo que le quiere decir a un jugador, como «celos@uuid», y si ya se lo dijo. Se guarda aunque ya esté dicho, para no
     * repetirlo.
     */
    final Map<String, Boolean> avisos = new TreeMap<>();
    /** De quién se separó, aunque su archivo diga que son pareja. */
    final Set<String> separados = new HashSet<>();
    /** Días seguidos sin confiar en su pareja. */
    int sinConfiar;
    /** Si puede morir. */
    boolean mortal;
    /** Lo que ha decidido hacer fuera de su agenda, en orden. Se guarda un día más, para que su plan no cambie hacia atrás. */
    final List<Cambio> cambios = new ArrayList<>();
    /** Lo que se propuso, o null. */
    Meta meta;
    /** El «desde» del último cambio en que ya hizo lo que iba a hacer. */
    long atendido;
    double estres;
    /** Días seguidos en crisis sin que nadie lo consuele. */
    int enCrisis;
    /** Si hoy le pasó algo malo, para que hoy no se recupere igual. */
    boolean malDia;

    public Mente(String persona, Caracter caracter) {
        this.persona = persona;
        this.familia = persona;
        this.propio = caracter;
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

    public Map<Integer, Version> versiones() {
        return Collections.unmodifiableMap(versiones);
    }

    public Map<String, Conclusion> conclusiones() {
        return Collections.unmodifiableMap(conclusiones);
    }

    /** Qué idea tiene de alguien, de -100 a 100. */
    public double idea(String otra) {
        return ideas.getOrDefault(otra, 0.0);
    }

    /** En qué cree, o null. */
    public Fe fe() {
        return fe;
    }

    public Fe.Devocion devocion() {
        return devocion;
    }

    public boolean esAutoridad() {
        return autoridad;
    }

    public Voz voz() {
        return voz;
    }

    /** Lo que más quiere, después de «quiero», o null. */
    public String anhelo() {
        return anhelo;
    }

    public boolean esAdulto() {
        return adulto;
    }

    /** Lo que le ha dicho a esa persona, o null si nunca han hablado. */
    public LoDicho loDicho(String otra) {
        return dicho.get(otra);
    }

    /** Lo mismo, y empieza a llevar la cuenta. */
    public LoDicho dicho(String otra) {
        return dicho.computeIfAbsent(otra, nueva -> new LoDicho());
    }

    public List<Cambio> cambios() {
        return Collections.unmodifiableList(cambios);
    }

    /** Lo que se propuso hacer con alguien, o null. */
    public Meta meta() {
        return meta;
    }

    /** Lo que está haciendo por su cuenta a esa hora del mundo, o null. */
    public Cambio enSuyo(long hora) {
        return cambios.stream().filter(uno -> uno.desde() <= hora && hora < uno.hasta()).findFirst().orElse(null);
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

    /** Cuánto quiere a alguien, de -100 a 100. */
    public double aprecio(String otra, Calendario calendario) {
        Lazo lazo = lazos.get(otra);
        return lazo == null ? 0 : lazo.carino(calendario.de(otra));
    }

    private static final Lazo EXTRANOS = Lazo.nuevo(0, null, 0);

    /** Todo lo que siente por alguien en este momento. */
    public Lazo lazo(String otra, Calendario calendario) {
        Lazo lazo = lazos.get(otra);
        return lazo == null ? EXTRANOS : lazo.ahora(calendario.de(otra));
    }

    public boolean esFamilia(String otra) {
        Lazo lazo = otra == null ? null : lazos.get(otra);
        return lazo != null && lazo.esFamilia();
    }

    /** Cambia lo que siente por alguien. */
    void mover(String otra, Lazo.Cambia cuanto, Calendario calendario) {
        long ahora = calendario.de(otra);
        lazos.put(otra, lazos.getOrDefault(otra, Lazo.nuevo(0, null, ahora)).mover(cuanto, ahora));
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

    static double intensidad(Vivencia una, long ahora) {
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

    /** Lo mismo con lo que sabe. Lo que marca una vida no se borra, pero tampoco cabe sin fin. */
    void ordenarVersiones(Map<Integer, Suceso> sucesos, Map<String, Hecho> hechos, long ahora) {
        record Peso(int numero, double cuanto, boolean siempre) {
        }
        List<Peso> pesos = new ArrayList<>();
        for (Version una : versiones.values()) {
            Suceso suceso = sucesos.get(una.suceso());
            Hecho hecho = suceso == null ? null : hechos.get(suceso.acto());
            double cuanto = hecho == null ? 0 : hecho.fuerza() * una.peso() * Math.pow(0.5, (double) (ahora - una.cuando()) / Calendario.DIA / hecho.dura());
            pesos.add(new Peso(una.suceso(), cuanto, hecho != null && hecho.imborrable() && una.laCree()));
        }
        pesos.sort(Comparator.comparingDouble(Peso::cuanto).reversed());
        int siempre = 0;
        int normales = 0;
        for (Peso uno : pesos) {
            if (uno.siempre && siempre < PARA_SIEMPRE) {
                siempre++;
            } else if (uno.cuanto < SE_OLVIDA || ++normales > SABE) {
                versiones.remove(uno.numero);
            }
        }
    }
}
