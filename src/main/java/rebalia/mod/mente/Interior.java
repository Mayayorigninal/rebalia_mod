package rebalia.mod.mente;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
            "le_importa", "o", "su_fe", "quiero");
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
        return mente.versiones().values().stream().anyMatch(una -> una.laCree() && oyente.equals(una.culpa())
                && pueblo.sucesos.get(una.suceso()).acto().equals(hecho)) || vivio(hecho, true);
    }

    public boolean puedeContar(String tema) {
        return cuenta(tema) != null;
    }

    /** Si no quiere ni verlo: por rencor, o porque acaba de hacerle algo que lo enojó mucho. */
    public boolean estaOfendido() {
        double aprecio = mente.aprecio(oyente, calendario());
        return aprecio <= OFENDIDO || aprecio < 0 && mente.vivencias().stream().anyMatch(una -> oyente.equals(una.quien())
                && una.emocion().es("enojo") && una.via() == Vivencia.Via.VIVIDO && mente.intensidad(una, calendario()) >= MUY_ENOJADO);
    }

    /** Todo lo que siente por quien le habla. */
    public Lazo lazo() {
        return mente.lazo(oyente, calendario());
    }

    public Trato trato() {
        return Trato.de(mente, oyente, calendario());
    }

    /** Lo que tiene pendiente con él, o null. */
    public Asunto pendiente() {
        return Asunto.pendiente(this);
    }

    /** Lo que decidió sobre él y todavía no le dice, o null. */
    public Conclusion porDecir() {
        Conclusion cual = mente.conclusiones.get(oyente);
        return cual == null || cual.dicha() ? null : cual;
    }

    public void yaLaDijo() {
        mente.conclusiones.computeIfPresent(oyente, (quien, cual) -> new Conclusion(cual.clase(), true));
    }

    void mover(Lazo.Cambia cuanto) {
        mente.mover(oyente, cuanto, calendario());
    }

    /** Lo que decidió decirle por un amor, como «celos», o null. */
    public String porAvisar() {
        return mente.avisos.entrySet().stream().filter(par -> !par.getValue() && par.getKey().endsWith(oyente))
                .map(par -> par.getKey().substring(0, par.getKey().length() - oyente.length())).findFirst().orElse(null);
    }

    public void yaLeAviso(String cual) {
        mente.avisos.put(cual + oyente, true);
    }

    void gusta(double cuanto) {
        double antes = lazo().gusta();
        cambiaGusta(cuanto > 0 && pueblo.amores().seOponen(mente, oyente) ? cuanto / 2 : cuanto);
        if (antes < Amores.ENAMORA && lazo().gusta() >= Amores.ENAMORA) {
            pueblo.amores().enamorarse(mente, oyente);
        }
    }

    private void cambiaGusta(double cuanto) {
        mente.lazos.computeIfPresent(oyente, (quien, lazo) -> lazo.conGusta(lazo.ahora(calendario().de(oyente)).gusta() + cuanto));
    }

    /** Las acciones del menú y por qué no se puede cada una, o null si se puede. Las que no vienen al caso no están. */
    public Map<AccionDelMenu, String> menu() {
        Map<AccionDelMenu, String> todas = new LinkedHashMap<>();
        for (AccionDelMenu una : pueblo.costumbres().acciones().values()) {
            String motivo = Permiso.motivo(una, this);
            if (motivo == null || !motivo.isEmpty()) {
                todas.put(una, motivo);
            }
        }
        return todas;
    }

    /** Quien le habla le hizo eso. */
    public void sentir(String hecho) {
        pueblo.paso(hecho, oyente, mente.persona(), List.of());
    }

    /** Lo que quien le habla le hizo con eso, para contárselo a él: «Le pegaste a Marta». Null si no hay nada que contar. */
    public String loQueHizo(String hecho) {
        return pueblo.loQueHizo(hecho, mente.persona());
    }

    // ---- Lo que cuenta ----

    /** De dónde sale lo que cuenta de ese tema, o null si no es de algo que recuerde. */
    private Vivencia vivencia(String tema) {
        return switch (tema) {
            case "hoy" -> masFuerte(una -> !oyente.equals(una.quien()) && calendario().de(una.quien()) - una.cuando() < Calendario.DIA / 2);
            case "causa" -> sentimiento();
            case "recuerdo" -> masFuerte(una -> !oyente.equals(una.quien()) && una != sentimiento());
            case "de_ti" -> masFuerte(una -> oyente.equals(una.quien()));
            default -> null;
        };
    }

    /** Si eso solo lo sabe porque se lo contaron. */
    public boolean seLoContaron(String tema) {
        Vivencia una = vivencia(tema);
        return tema.equals("chisme") || una != null && una.via() == Vivencia.Via.OIDO;
    }

    /** Lo que dice de eso, o null si no tiene nada que decir. */
    public String cuenta(String tema) {
        return switch (tema) {
            case "su_fe" -> mente.fe == null ? null : mente.fe.nombre();
            case "quiero" -> mente.anhelo;
            case "hoy", "causa", "recuerdo", "de_ti" -> porque(vivencia(tema));
            case "o" -> pueblo.quien(mente.persona()).mujer() ? "a" : "o";
            case "emocion" -> sentimiento() == null ? "calma" : sentimiento().emocion().palabra();
            case "animo" -> animo();
            case "caracter" -> mente.caracter().descripcion();
            case "le_importa" -> leImporta();
            case "chisme" -> chisme();
            case "amigo" -> alguien(true);
            case "rival" -> alguien(false);
            case "familiar" -> mente.lazos().entrySet().stream().filter(par -> par.getValue().esFamilia() && vive(par.getKey()))
                    .map(par -> nombrar(par.getKey())).findFirst().orElse(null);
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

    /** Lo que más valora, para contarlo. */
    public String leImporta() {
        return mente.caracter().loMasImportante().stream().map(cual -> pueblo.costumbres().valores().getOrDefault(cual, cual))
                .reduce((a, b) -> a + " y " + b).orElse("nada en especial");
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
        Version una = pueblo.chismes().paraContar(mente, oyente);
        return una == null ? null : decir(una);
    }

    /** Como lo cuenta esta persona: con quien ella cree que fue, y tan exagerado como lo oyó. */
    String decir(Version una) {
        Suceso suceso = pueblo.sucesos.get(una.suceso());
        Hecho.Relato relato = pueblo.hechos().get(suceso.acto()).relato();
        return llenar(mente.persona().equals(suceso.victima()) ? relato.deOtro() : Hecho.Relato.en(relato.chisme(), una.grado()), una.culpa(),
                suceso.victima());
    }

    private void yaLoConto() {
        Version una = pueblo.chismes().paraContar(mente, oyente);
        if (una != null) {
            pueblo.chismes().contada(mente, una, oyente);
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
        String texto = una.victima() == null ? fueEl ? relato.aTi() : relato.deOtro() : Hecho.Relato.en(fueEl ? relato.loQueHiciste() : relato.chisme(), grado(una));
        return llenar(texto, una.quien(), una.victima());
    }

    private int grado(Vivencia una) {
        Version suya = mente.versiones().get(una.suceso());
        return suya == null ? 1 : suya.grado();
    }

    private String llenar(String texto, String quien, String victima) {
        return texto.replace("{quien}", Objects.requireNonNullElse(nombrar(quien), "alguien"))
                .replace("{victima}", Objects.requireNonNullElse(nombrar(victima), "alguien"));
    }

    /** «Marta», o «mi hermana Marta» si es su familia. */
    public String nombrar(String persona) {
        if (persona == null) {
            return null;
        }
        Quien quien = pueblo.quien(persona);
        Lazo lazo = mente.lazos().get(persona);
        return lazo != null && lazo.esFamilia() ? "mi " + lazo.es().palabra(quien.mujer()) + " " + quien.primero() : quien.primero();
    }
}
