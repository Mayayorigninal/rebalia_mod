package rebalia.mod.mente;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

/**
 * La mente de un NPC vista por quien le habla: qué siente, qué piensa de él y qué le puede contar. Con esto trabajan las
 * condiciones, las acciones y los huecos de los diálogos.
 *
 * @param oyente la persona con quien habla
 */
public record Interior(Comunidad pueblo, Mente mente, String oyente) {
    /** Lo que alguien puede tener para contar, para la condición «puede_contar». */
    public static final List<String> TEMAS = List.of("causa", "chisme", "amigo", "rival", "familiar", "recuerdo", "de_ti");
    /** Lo que llena la mente en un texto. */
    public static final Set<String> HUECOS = Set.of("causa", "chisme", "amigo", "rival", "familiar", "recuerdo", "de_ti", "emocion", "animo", "caracter",
            "le_importa", "o");
    /** Con esto algo ya se cuenta como recuerdo y no solo como lo de hoy. */
    private static final double SE_CUENTA = 20;
    private static final double OFENDIDO = -45;
    private static final double MUY_ENOJADO = 45;

    private Calendario calendario() {
        return pueblo.calendario();
    }

    public Vivencia sentimiento() {
        return mente.sentimiento(calendario());
    }

    public Aprecio aprecio() {
        return Aprecio.de(mente.aprecio(oyente, calendario()));
    }

    /** De -100 a 100. No se le enseña a nadie. */
    public double cuantoLoQuiere() {
        return mente.aprecio(oyente, calendario());
    }

    /** Lo que siente por quien ocupa ese id. */
    public Aprecio aprecioPor(String id) {
        return Aprecio.de(mente.aprecio(pueblo.personaDe(id), calendario()));
    }

    /**
     * Si recuerda algo así.
     *
     * @param deOyente si solo cuenta lo que hizo quien le habla
     */
    public boolean vivio(String hecho, boolean deOyente) {
        return mente.vivencias().stream().anyMatch(una -> una.hecho().equals(hecho) && (!deOyente || oyente.equals(una.quien())));
    }

    /** Si alguien le contó o vio que quien le habla hizo eso. */
    public boolean sabe(String hecho) {
        return pueblo.noticias.stream().anyMatch(una -> una.hecho().equals(hecho) && oyente.equals(una.quien())
                && mente.noticias.containsKey(una.numero())) || vivio(hecho, true);
    }

    public boolean puedeContar(String tema) {
        return cuenta(tema) != null;
    }

    /** Si no quiere ni verlo: por rencor, o porque acaba de hacerle algo que lo enojó mucho. */
    public boolean estaOfendido() {
        double aprecio = mente.aprecio(oyente, calendario());
        return aprecio <= OFENDIDO || aprecio < 0 && mente.vivencias().stream().anyMatch(una -> oyente.equals(una.quien())
                && una.emocion() == Emocion.ENOJO && una.via() == Vivencia.Via.VIVIDO && mente.intensidad(una, calendario()) >= MUY_ENOJADO);
    }

    /** Quien le habla le hizo eso. */
    public void sentir(String hecho) {
        pueblo.paso(hecho, oyente, mente.persona(), List.of());
    }

    // ---- Lo que cuenta ----

    /** Lo que dice de eso, o null si no tiene nada que decir. */
    public String cuenta(String tema) {
        return switch (tema) {
            case "o" -> pueblo.quien(mente.persona()).mujer() ? "a" : "o";
            case "emocion" -> sentimiento() == null ? "calma" : sentimiento().emocion().palabra();
            case "animo" -> animo();
            case "caracter" -> mente.caracter().descripcion();
            case "le_importa" -> mente.caracter().loQueLeImporta();
            case "causa" -> porque(sentimiento());
            case "chisme" -> chisme();
            case "amigo" -> alguien(true);
            case "rival" -> alguien(false);
            case "familiar" -> mente.lazos().entrySet().stream().filter(par -> par.getValue().esFamilia() && vive(par.getKey()))
                    .map(par -> nombrar(par.getKey())).findFirst().orElse(null);
            case "recuerdo" -> porque(masFuerte(una -> !oyente.equals(una.quien()) && una != sentimiento()));
            case "de_ti" -> porque(masFuerte(una -> oyente.equals(una.quien())));
            default -> null;
        };
    }

    /** Lo mismo, y ya no volverá a contarle ese chisme. */
    public String contar(String tema) {
        String cuenta = cuenta(tema);
        if (tema.equals("chisme")) {
            yaLoConto();
        }
        return cuenta;
    }

    private String animo() {
        double animo = mente.animo(calendario());
        return animo > 45 ? "de maravilla" : animo > 12 ? "bien" : animo > -12 ? "como siempre" : animo > -45 ? "mal" : "muy mal";
    }

    private boolean vive(String persona) {
        return pueblo.esta(persona);
    }

    private String alguien(boolean querido) {
        Comparator<String> porAprecio = Comparator.comparingDouble(otra -> mente.aprecio(otra, calendario()));
        String cual = mente.lazos().entrySet().stream().filter(par -> vive(par.getKey()) && !par.getValue().esFamilia()).map(par -> par.getKey())
                .max(querido ? porAprecio : porAprecio.reversed()).orElse(null);
        Aprecio suyo = cual == null ? Aprecio.NEUTRAL : Aprecio.de(mente.aprecio(cual, calendario()));
        return (querido ? Aprecio.AMISTAD : Aprecio.DISGUSTO).incluye(suyo) ? nombrar(cual) : null;
    }

    private Vivencia masFuerte(Predicate<Vivencia> cual) {
        return mente.vivencias().stream().filter(cual).filter(una -> mente.recuerda(una, pueblo.hechos(), calendario()) >= SE_CUENTA)
                .max(Comparator.comparingDouble(una -> mente.recuerda(una, pueblo.hechos(), calendario()))).orElse(null);
    }

    private String chisme() {
        Noticia una = pueblo.paraContar(mente, oyente);
        return una == null ? null : decir(una);
    }

    String decir(Noticia una) {
        return llenar(mente.persona().equals(una.victima()) ? pueblo.hechos().get(una.hecho()).relato().deOtro()
                : pueblo.hechos().get(una.hecho()).relato().chisme(), una.quien(), una.victima());
    }

    private void yaLoConto() {
        Noticia una = pueblo.paraContar(mente, oyente);
        if (una != null) {
            pueblo.contada(mente, una, oyente);
        }
    }

    /** Lo que sigue a «porque», dicho a quien escucha. */
    public String porque(Vivencia una) {
        Hecho hecho = una == null ? null : pueblo.hechos().get(una.hecho());
        if (hecho == null || oyente.equals(una.victima())) {
            return null;
        }
        boolean fueEl = oyente.equals(una.quien());
        Hecho.Relato relato = hecho.relato();
        String texto = una.victima() == null ? fueEl ? relato.aTi() : relato.deOtro() : fueEl ? relato.loQueHiciste() : relato.chisme();
        return llenar(texto, una.quien(), una.victima());
    }

    private String llenar(String texto, String quien, String victima) {
        return texto.replace("{quien}", Objects.requireNonNullElse(nombrar(quien), "alguien"))
                .replace("{victima}", Objects.requireNonNullElse(nombrar(victima), "alguien"));
    }

    /** «Marta», o «mi hermana Marta» si es su familia. */
    private String nombrar(String persona) {
        if (persona == null) {
            return null;
        }
        Quien quien = pueblo.quien(persona);
        Lazo lazo = mente.lazos().get(persona);
        return lazo != null && lazo.esFamilia() ? "mi " + lazo.es().palabra(quien.mujer()) + " " + quien.primero() : quien.primero();
    }
}
