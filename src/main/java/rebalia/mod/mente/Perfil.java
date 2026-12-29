package rebalia.mod.mente;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Lo que se ve de alguien al hablarle, para no tener que adivinarlo: su humor, cómo es, si tiene pareja, quién es su familia.
 * Por qué se siente así y a quién quiere no están: eso se le pregunta.
 */
public final class Perfil {
    /** Con menos que esto, de 100, lo que siente no le cambia la cara. */
    private static final double SE_NOTA = 12;
    private static final double POCO = 30;
    private static final double MUCHO = 60;

    /**
     * @param icono   qué símbolo lleva, como «familia» o «humor_triste»
     * @param siempre si se lee sin tocar nada; los demás son un símbolo que se explica al ponerle el ratón encima
     * @param detalle lo que se lee al ponerle el ratón encima, un renglón cada uno
     */
    public record Dato(String icono, boolean siempre, String texto, List<String> detalle) {
    }

    private Perfil() {
    }

    /** @param edad la que dice su archivo, o -1 */
    public static List<Dato> de(Interior interior, int edad) {
        List<Dato> todos = new ArrayList<>();
        Mente suya = interior.mente();
        boolean mujer = interior.pueblo().quien(suya.persona()).mujer();
        todos.add(humor(interior, mujer));
        todos.add(new Dato("personalidad", true, suya.caracter().enCorto(mujer), suya.caracter().loQueSeNota(interior.leImporta())));
        if (edad >= 0 || !suya.esAdulto()) {
            todos.add(new Dato("edad", false, edad >= 0 ? edad + (edad == 1 ? " año" : " años") : conGenero("Niñ{o}", mujer), List.of()));
        }
        if (suya.esAdulto()) {
            todos.add(pareja(interior, mujer));
        }
        todos.add(familia(interior));
        todos.add(new Dato("fe", false, suya.fe() == null ? "Sin religión" : "Cree en " + suya.fe().nombre(), suya.fe() == null ? List.of() : List.of(
                switch (suya.devocion()) {
                    case MUCHA -> "Su fe es lo primero";
                    case NORMAL -> "La sigue como casi todos";
                    case POCA -> "No le da muchas vueltas";
                })));
        todos.add(new Dato("trato", false, trato(interior, mujer), List.of()));
        return todos;
    }

    /** Lo que importa para entender algo que dijo. El último, «porque», cuenta lo que esa persona se guarda. */
    public static List<Dato> alHablar(Interior interior) {
        Mente suya = interior.mente();
        var calendario = interior.pueblo().calendario();
        boolean mujer = interior.pueblo().quien(suya.persona()).mujer();
        List<String> porque = new ArrayList<>();
        Vivencia siente = interior.sentimiento();
        if (siente != null) {
            String causa = interior.porque(siente);
            String palabra = siente.emocion().palabra();
            porque.add(Character.toUpperCase(palabra.charAt(0)) + palabra.substring(1) + ", " + Math.round(suya.intensidad(siente, calendario)) + " de 100" + (causa == null ? "" : ": porque " + causa));
        }
        porque.add("Ánimo, " + Math.round(suya.animo(calendario)) + " (de -100 a 100)");
        porque.add("Normalmente habla " + suya.voz().tono());
        return List.of(humor(interior, mujer), new Dato("personalidad", true, suya.caracter().enCorto(mujer), suya.caracter().loQueSeNota(interior.leImporta())),
                new Dato("trato", true, trato(interior, mujer), List.of()), new Dato("porque", false, "", porque));
    }

    static String conGenero(String texto, boolean mujer) {
        return texto.replace("{o}", mujer ? "a" : "o");
    }

    // ---- Humor ----

    private static Dato humor(Interior interior, boolean mujer) {
        Mente suya = interior.mente();
        var calendario = interior.pueblo().calendario();
        double animo = suya.animo(calendario);
        String general = animo > 45 ? "De muy buen humor" : animo > 12 ? "De buen humor" : animo > -12 ? "Tranquil{o}" : animo > -45 ? "De mal humor" : "De muy mal humor";
        String cara = animo > 12 ? "humor_contento" : animo > -12 ? "humor_normal" : "humor_triste";
        Vivencia siente = interior.sentimiento();
        double cuanto = siente == null ? 0 : suya.intensidad(siente, calendario);
        if (cuanto < SE_NOTA) {
            return new Dato(cara, true, conGenero(general, mujer), List.of());
        }
        String texto = conGenero(comoEsta(siente.emocion()), mujer);
        return new Dato(cara(siente.emocion()), true, cuanto > MUCHO ? "Muy " + texto : cuanto < POCO ? "Un poco " + texto : Character.toUpperCase(texto.charAt(0)) + texto.substring(1),
                List.of("En general: " + conGenero(general, mujer).toLowerCase(Locale.ROOT)));
    }

    private static String cara(Emocion cual) {
        return switch (cual) {
            case ALEGRIA, GRATITUD, SATISFACCION, ADMIRACION, DIVERSION, ALIVIO, RESPETO -> "humor_contento";
            case TRISTEZA, SOLEDAD, PENA -> "humor_triste";
            case ENOJO, INDIGNACION -> "humor_enojado";
            case MIEDO, DESCONFIANZA -> "humor_asustado";
            case CULPA, VERGUENZA -> "humor_apenado";
            case SORPRESA -> "humor_sorprendido";
        };
    }

    private static String comoEsta(Emocion cual) {
        return switch (cual) {
            case ALEGRIA -> "content{o}";
            case GRATITUD -> "agradecid{o}";
            case ALIVIO -> "aliviad{o}";
            case TRISTEZA -> "triste";
            case MIEDO -> "asustad{o}";
            case ENOJO -> "enojad{o}";
            case CULPA -> "arrepentid{o}";
            case SOLEDAD -> "sol{o}";
            case PENA -> "apenad{o} por alguien";
            case SATISFACCION -> "satisfech{o}";
            case DESCONFIANZA -> "desconfiad{o}";
            case INDIGNACION -> "indignad{o}";
            case ADMIRACION -> "admirad{o}";
            case VERGUENZA -> "avergonzad{o}";
            case RESPETO -> "impresionad{o}";
            case DIVERSION -> "divertid{o}";
            case SORPRESA -> "sorprendid{o}";
        };
    }

    // ---- Su gente ----

    private static Dato pareja(Interior interior, boolean mujer) {
        var pueblo = interior.pueblo();
        List<String> parejas = interior.mente().lazos().entrySet().stream().filter(par -> par.getValue().es() == Parentesco.PAREJA)
                .map(par -> par.getKey()).sorted().toList();
        List<String> viven = parejas.stream().filter(una -> !pueblo.murio(una)).toList();
        if (viven.contains(interior.oyente())) {
            return new Dato("pareja", false, conGenero("Casad{o} contigo", mujer), viven.stream().filter(una -> !una.equals(interior.oyente()))
                    .map(una -> "También con " + pueblo.quien(una).nombre()).toList());
        }
        if (!viven.isEmpty()) {
            return new Dato("pareja", false, conGenero("Casad{o} con ", mujer) + String.join(" y ", viven.stream().map(una -> pueblo.quien(una).nombre()).toList()),
                    List.of());
        }
        return parejas.isEmpty() ? new Dato("soltero", false, conGenero("Solter{o}", mujer), List.of())
                : new Dato("soltero", false, conGenero("Viud{o} de ", mujer) + pueblo.quien(parejas.getFirst()).nombre(), List.of());
    }

    private static Dato familia(Interior interior) {
        var pueblo = interior.pueblo();
        List<String> suya = interior.mente().lazos().entrySet().stream().filter(par -> par.getValue().esFamilia())
                .sorted(Comparator.comparing((Map.Entry<String, Lazo> par) -> par.getValue().es()).thenComparing(par -> pueblo.quien(par.getKey()).nombre()))
                .map(par -> {
                    Quien quien = pueblo.quien(par.getKey());
                    String es = par.getValue().es().palabra(quien.mujer());
                    return Character.toUpperCase(es.charAt(0)) + es.substring(1) + ": " + (par.getKey().equals(interior.oyente()) ? "tú" : quien.nombre())
                            + (pueblo.murio(par.getKey()) ? " (murió)" : "");
                }).toList();
        return new Dato("familia", false, suya.isEmpty() ? "Sin familia en el pueblo" : "Su familia", suya);
    }

    private static String trato(Interior interior, boolean mujer) {
        return conGenero(switch (interior.trato()) {
            case ASUSTADO -> "Te tiene miedo";
            case OFENDIDO -> "Está ofendid{o} contigo";
            case AGRADECIDO -> "Te está agradecid{o}";
            case AMIGO -> "Se lleva muy bien contigo";
            case CONOCIDO -> "Ya te conoce";
            case DESCONOCIDO -> "No te conoce";
        }, mujer);
    }
}
