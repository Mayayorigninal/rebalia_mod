package rebalia.mod.dialogo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import rebalia.mod.mente.Asunto;
import rebalia.mod.mente.Calendario;
import rebalia.mod.mente.Conclusion;
import rebalia.mod.mente.Fe;
import rebalia.mod.mente.Interior;
import rebalia.mod.mente.LoDicho;
import rebalia.mod.mente.Respuesta;
import rebalia.mod.mente.Vivencia;

/**
 * Lo que lleva alguien con mente a una plática con un jugador: de qué quiere hablar, qué le acaban de contestar y qué ya le
 * dijo. Con eso escoge entre las {@link Piezas}. Dura lo que la charla.
 */
public final class Hablando {
    /** Los que se llenan con lo que se está hablando. */
    static final Set<String> HUECOS = Set.of("victima", "cuento", "hoy", "otro");
    /** Con más que esto está bien, y con menos que lo contrario, mal. */
    private static final double SE_NOTA = 15;
    private static final double CERCANIA = 25;
    private static final double ENEMISTAD = -50;
    private static final String SALUDO = "apertura";
    private static final long HACE_UN_RATO = Calendario.DIA / 12;
    /** Cuánto pesa que una frase venga más al caso, contra la suerte. */
    private static final double POR_PUNTO = 0.5;

    private final Interior interior;
    private final Piezas piezas;
    private final Contexto contexto;
    /** Lo que ya se sabe de esta plática y no hay que averiguar, como el chisme que se cuentan dos vecinos. */
    private final Map<String, String> sabido;
    private final Asunto asunto;
    private final Conclusion conclusion;
    private final long haceCuanto;
    private boolean pendiente;
    private String otro;
    private String hoy;
    /** De dónde salió «hoy», o null si le pasó de verdad. */
    private Trozo trozoDeHoy;
    private String a;
    private String fin;

    public Hablando(Interior interior, Piezas piezas, Contexto contexto) {
        this(interior, piezas, contexto, Map.of());
    }

    public Hablando(Interior interior, Piezas piezas, Contexto contexto, Map<String, String> sabido) {
        this.sabido = sabido;
        this.interior = interior;
        this.piezas = piezas;
        this.contexto = contexto;
        this.asunto = interior.pendiente();
        this.pendiente = asunto != null;
        this.conclusion = interior.porDecir();
        this.haceCuanto = dicho() == null ? -1 : dicho().hace(ahora());
    }

    private long ahora() {
        return interior.pueblo().calendario().de(interior.oyente());
    }

    /** Null si nunca han hablado. */
    private LoDicho dicho() {
        return interior.mente().loDicho(interior.oyente());
    }

    public Interior interior() {
        return interior;
    }

    // ---- Lo que preguntan las condiciones ----

    /** Lo que vale ese campo de {@link rebalia.mod.dialogo.condiciones.DeLaPlatica}, o null si no viene al caso. */
    String campo(String cual) {
        if (sabido.containsKey(cual)) {
            return sabido.get(cual);
        }
        var suya = interior.mente();
        return switch (cual) {
            case "trato" -> interior.trato().nombre();
            case "voz" -> suya.voz().nombre();
            case "fe" -> suya.fe() == null ? Fe.NINGUNA : suya.fe().id();
            case "devocion" -> suya.fe() == null ? null : suya.devocion().nombre();
            case "animo" -> animo();
            case "rel" -> relacion();
            case "faena" -> contexto.faena() == null ? null : contexto.faena().nombre();
            case "otra_vez" -> haceCuanto >= 0 && haceCuanto < HACE_UN_RATO ? "sí" : "no";
            case "ayer" -> haceCuanto >= Calendario.DIA / 2 && haceCuanto < Calendario.DIA * 3 / 2 ? "sí" : "no";
            case "a" -> a;
            case "fin" -> fin;
            case "idea" -> conclusion == null || interior.porDecir() == null ? null : conclusion.clase().nombre();
            case "tema" -> pendiente ? "pendiente" : interior.porDecir() != null ? "conclusion" : null;
            case "le_cae" -> leCae();
            default -> asunto == null ? null : delAsunto(cual);
        };
    }

    /** Si de lo que quiere hablar solo sabe lo que le contaron. */
    boolean seLoContaron() {
        return asunto != null && asunto.vivencia().via() == Vivencia.Via.OIDO;
    }

    private String delAsunto(String cual) {
        var una = asunto.vivencia();
        return switch (cual) {
            case "rol" -> asunto.papel().nombre();
            case "emo" -> una.emocion().nombre();
            case "emo2" -> una.segunda() == null ? null : una.segunda().nombre();
            case "grado" -> Integer.toString(asunto.grado());
            case "suceso" -> una.hecho();
            case "fue" -> asunto.fueMalo() ? "malo" : "bueno";
            case "via" -> una.via().name().toLowerCase(Locale.ROOT);
            default -> null;
        };
    }

    private String animo() {
        double animo = interior.mente().animo(interior.pueblo().calendario());
        return animo > SE_NOTA ? "bien" : animo < -SE_NOTA ? "mal" : "normal";
    }

    private String relacion() {
        var lazo = interior.lazo();
        if (lazo.es() != null) {
            return switch (lazo.es()) {
                case PAREJA -> "pareja";
                case PADRES -> "hijo";
                default -> "familia";
            };
        }
        return lazo.carino() < ENEMISTAD ? "enemigo" : "nada";
    }

    private String leCae() {
        String quien = otro();
        double cuanto = quien == null ? 0 : interior.mente().aprecio(quien, interior.pueblo().calendario());
        return quien == null ? null : cuanto > CERCANIA ? "bien" : cuanto < -CERCANIA ? "mal" : "igual";
    }

    /** De quién se puede hablar: alguien del pueblo que no sea de su familia. */
    private String otro() {
        if (otro == null) {
            List<String> conocidos = interior.mente().lazos().entrySet().stream()
                    .filter(par -> interior.pueblo().esta(par.getKey()) && !par.getValue().esFamilia()).map(Map.Entry::getKey).toList();
            otro = conocidos.isEmpty() ? null : conocidos.get(contexto.azar(conocidos.size()));
        }
        return otro;
    }

    // ---- Lo que contesta el jugador ----

    /** El jugador le contestó eso sobre lo que hablaban. */
    public void responder(Respuesta cual) {
        if (asunto != null) {
            contesta(cual.nombre(), cual.dar(asunto));
        }
    }

    void contesta(String que, String como) {
        a = que;
        fin = como;
    }

    /** Ya se vieron: la próxima vez no se saludarán como desconocidos. */
    void hablaron() {
        interior.mente().dicho(interior.oyente()).hablaron(ahora());
    }

    // ---- Lo que dice ----

    /** Con qué se llena ese hueco, o null si no hay con qué. */
    String hueco(String cual) {
        if (sabido.containsKey(cual)) {
            return sabido.get(cual);
        }
        return switch (cual) {
            case "victima" -> asunto == null ? null : asunto.victima();
            case "cuento" -> asunto == null ? null : asunto.cuento();
            case "hoy" -> hoy();
            case "otro" -> otro() == null ? null : interior.nombrar(otro());
            default -> null;
        };
    }

    /** Lo que le pasó hoy o, si no le pasó nada, algo de su trabajo. */
    private String hoy() {
        if (hoy == null) {
            hoy = interior.cuenta("hoy");
        }
        if (hoy == null) {
            Piezas.Opcion una = escoger(piezas.queVienenAlCaso(LectorDePiezas.HOY, contexto, esMujer()));
            trozoDeHoy = una == null ? null : contexto.correcciones().trozo(una.origen(), una.texto(), this::conSuGenero, true).por(razon(una));
            hoy = una == null ? null : trozoDeHoy.dicho();
        }
        return hoy == null ? null : conSuGenero(hoy);
    }

    private String conSuGenero(String texto) {
        return texto.replace("{o}", esMujer() ? "a" : "o");
    }

    private boolean esMujer() {
        return interior.pueblo().quien(interior.mente().persona()).mujer();
    }

    /** @return null si no tiene nada que decir */
    public String decir(List<String> momentos) {
        List<Trozo> trozos = trozos(momentos, List.of());
        return trozos.isEmpty() ? null : Trozo.juntar(trozos);
    }

    public List<Trozo> trozos(List<String> momentos) {
        return trozos(momentos, List.of());
    }

    /**
     * Arma lo que dice con una pieza de cada momento. Los que no vienen al caso se saltan.
     *
     * @param tambien otras frases que valen lo mismo que las piezas; su lugar en la lista no importa
     * @return vacía si no tiene nada que decir
     */
    List<Trozo> trozos(List<String> momentos, List<Piezas.Opcion> tambien) {
        List<Trozo> partes = new ArrayList<>();
        for (String momento : momentos) {
            List<Piezas.Opcion> opciones = new ArrayList<>(piezas.queVienenAlCaso(momento, contexto, esMujer()));
            if (momento.equals(momentos.getFirst())) {
                opciones.addAll(tambien);
            }
            Piezas.Opcion una = escoger(opciones);
            if (una != null) {
                agregar(una, partes);
                anotar(momento, una);
            }
        }
        String aviso = momentos.contains(SALUDO) ? interior.porAvisar() : null;
        Piezas.Opcion suya = aviso == null ? null : escoger(piezas.queVienenAlCaso(aviso, contexto, esMujer()));
        if (suya != null) {
            agregar(suya, partes);
            interior.yaLeAviso(aviso);
        }
        return partes;
    }

    private void agregar(Piezas.Opcion una, List<Trozo> partes) {
        Trozo trozo = contexto.correcciones().trozo(una.origen(), una.texto(), contexto).por(razon(una));
        partes.add(una.origen().momento().equals("hecho") && seLoContaron() ? trozo.como(Parte.Clase.RUMOR) : trozo);
        if (trozoDeHoy != null && trozo.texto().contains("{hoy}")) {
            partes.add(trozoDeHoy);
        }
    }

    /** Null si está escrita entera en un diálogo. */
    private Razon razon(Piezas.Opcion una) {
        return una.origen().momento().isEmpty() ? null : new Razon(una.origen().codigo(), una.origen().momento(), una.si().vozQuePide(),
                una.si().explicar(contexto), una.entre());
    }

    private void anotar(String momento, Piezas.Opcion una) {
        interior.mente().dicho(interior.oyente()).anotar(una.texto());
        if (una.unica()) {
            interior.pueblo().esDe(una.texto(), interior.mente().persona());
        }
        if (momento.equals("concluye")) {
            interior.yaLaDijo();
        } else if (pendiente && (momento.equals("hecho") || momento.equals("siento"))) {
            pendiente = false;
            asunto.hablado();
        }
    }

    /**
     * Entre las que no le ha dicho, una de las que más vienen al caso. Si ya le dijo todas, la que hace más tiempo. Las que
     * alguien marcó con «no me gusta» solo se dicen si ninguna otra viene igual de bien al caso.
     */
    private Piezas.Opcion escoger(List<Piezas.Opcion> opciones) {
        List<Piezas.Opcion> todas = opciones.stream().filter(una -> !una.unica() || interior.pueblo().leToca(una.texto(), interior.mente().persona())).toList();
        double mejores = todas.stream().mapToDouble(Piezas.Opcion::puntos).max().orElse(0) - 1;
        List<Piezas.Opcion> buenas = todas.stream().filter(una -> !contexto.correcciones().noGusta(una.origen(), una.texto())).toList();
        List<Piezas.Opcion> puede = buenas.stream().anyMatch(una -> una.puntos() >= mejores) ? buenas : todas;
        LoDicho dicho = dicho();
        List<Piezas.Opcion> nuevas = puede.stream().filter(una -> dicho == null || dicho.hace(una.texto()) < 0).toList();
        if (nuevas.isEmpty()) {
            return puede.stream().max(Comparator.comparingInt(una -> dicho.hace(una.texto()))).orElse(null);
        }
        double tope = nuevas.stream().mapToDouble(Piezas.Opcion::puntos).max().orElseThrow() - 1;
        int entre = (int) nuevas.stream().filter(una -> una.puntos() >= tope).count();
        Piezas.Opcion mejor = null;
        double suyo = Double.NEGATIVE_INFINITY;
        for (Piezas.Opcion una : nuevas) {
            double puntos = una.puntos() * POR_PUNTO + contexto.azar(1000) / 1000.0;
            if (una.puntos() >= tope && puntos > suyo) {
                mejor = una;
                suyo = puntos;
            }
        }
        return mejor.entre(entre);
    }
}
