package rebalia.mod.dialogo;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import rebalia.mod.datos.Campos;
import rebalia.mod.mente.Interior;

/** Los huecos que se llenan al hablar: {jugador}, {npc}, {monedas}, {cuenta:clave} y lo que cuenta quien tiene mente, como {causa}. */
public final class Textos {
    /** No confunde las llaves de un comando, como {"text":"hola"}, con un hueco. */
    static final Pattern HUECO = Pattern.compile("\\{(\\p{L}(?:[^{}\"]|\\{npc})*)}");
    static final String CUENTA = "cuenta:";

    private Textos() {
    }

    /** Esos huecos y los que llena la mente. */
    static Set<String> conLosDeLaMente(String... otros) {
        Set<String> todos = new HashSet<>(Interior.HUECOS);
        todos.addAll(Arrays.asList(otros));
        todos.addAll(Hablando.HUECOS);
        return todos;
    }

    /** {Hoy} se puede escribir como {hoy}: la mayúscula se pone sola al empezar una frase. */
    static String enMinusculas(String texto) {
        return HUECO.matcher(texto).replaceAll(hueco -> Matcher.quoteReplacement(hueco.group().toLowerCase(Locale.ROOT)));
    }

    /** Si hay con qué llenar todos sus huecos. */
    static boolean sePuedeLlenar(String texto, Contexto contexto) {
        return texto.indexOf('{') < 0 || HUECO.matcher(texto).results().map(uno -> uno.group(1)).allMatch(cual ->
                contexto.hablando() != null && contexto.hablando().hueco(cual) != null || !Hablando.HUECOS.contains(cual)
                        && (!Interior.HUECOS.contains(cual) || contexto.interior() != null && contexto.interior().puedeContar(cual)));
    }

    /** Si con esos huecos cuenta algo que le contaron. Un chisme siempre lo es, aunque quien lo cuente diga que lo vio. */
    static Parte.Clase clase(String texto, Contexto contexto) {
        if (texto.indexOf('{') < 0 || contexto.interior() == null) {
            return Parte.Clase.DICHO;
        }
        return HUECO.matcher(texto).results().map(uno -> uno.group(1)).anyMatch(cual -> cual.equals("cuento")
                ? contexto.hablando() != null && contexto.hablando().seLoContaron() : contexto.interior().seLoContaron(cual))
                ? Parte.Clase.RUMOR : Parte.Clase.DICHO;
    }

    /** El chisme que va a contar con esa frase, o "" si no cuenta ninguno o ya se sabe cuál. */
    static String chisme(String texto, Contexto contexto) {
        String cuenta = !texto.contains("{chisme}") || contexto.interior() == null || contexto.hablando().hueco("chisme") != null ? null
                : contexto.interior().contar("chisme");
        return cuenta == null ? "" : cuenta;
    }

    /** Para lo que se lee: {npc} es su nombre. */
    public static String llenar(String texto, Contexto contexto) {
        return llenar(texto, contexto, contexto.jugador(), contexto.nombreDelNpc());
    }

    /** Llena solo ese hueco, con mayúscula si empieza la frase. */
    public static String poner(String texto, String hueco, String valor) {
        int donde = texto.indexOf("{" + hueco + "}");
        return donde < 0 || valor.isEmpty() ? texto : texto.substring(0, donde) + (empiezaFrase(texto, donde) ? conMayuscula(valor) : valor)
                + texto.substring(donde + hueco.length() + 2);
    }

    private static String conMayuscula(String valor) {
        return Character.toUpperCase(valor.charAt(0)) + valor.substring(1);
    }

    /** Para claves y comandos: {npc} es su id. */
    public static String clave(String texto, Contexto contexto) {
        return llenar(texto, contexto, contexto.jugadorEnComandos(), contexto.npc());
    }

    /** Avisa de los huecos que no existen y anota los recuerdos que se muestran. */
    static String revisar(String texto, int linea, Campos campos, Menciones menciones, Set<String> validos) {
        Matcher huecos = HUECO.matcher(texto);
        while (huecos.find()) {
            String hueco = huecos.group(1);
            if (hueco.startsWith(CUENTA)) {
                menciones.agregar(Menciones.Tipo.LEE, hueco.substring(CUENTA.length()), linea);
            } else if (!validos.contains(hueco)) {
                campos.aviso(linea, "no conozco «" + huecos.group() + "». Puede ser: "
                        + validos.stream().sorted().map(uno -> "{" + uno + "}").collect(Collectors.joining(", "))
                        + " o {cuenta:clave}");
            }
        }
        return texto;
    }

    private static String llenar(String texto, Contexto contexto, String jugador, String npc) {
        if (texto.indexOf('{') < 0) {
            return texto;
        }
        return HUECO.matcher(texto).replaceAll(hueco -> {
            String nombre = hueco.group(1);
            String valor = switch (nombre) {
                case "jugador" -> jugador;
                case "npc" -> npc;
                case "monedas" -> Long.toString(contexto.monedas());
                default -> nombre.startsWith(CUENTA)
                        ? Long.toString(contexto.memoria().valor(nombre.substring(CUENTA.length()).replace("{npc}", contexto.npc())))
                        : Interior.HUECOS.contains(nombre) || Hablando.HUECOS.contains(nombre) ? deLaMente(nombre, contexto, empiezaFrase(texto, hueco.start())) : hueco.group();
            };
            return Matcher.quoteReplacement(valor);
        });
    }

    /** Lo que no tiene que contar se calla. */
    private static String deLaMente(String hueco, Contexto contexto, boolean alPrincipio) {
        String cuenta = contexto.hablando() == null ? null : contexto.hablando().hueco(hueco);
        if (cuenta == null && contexto.interior() != null && !Hablando.HUECOS.contains(hueco)) {
            cuenta = contexto.interior().contar(hueco);
        }
        return cuenta == null || cuenta.isEmpty() ? "…" : alPrincipio ? conMayuscula(cuenta) : cuenta;
    }

    /** Si lo que va ahí es lo primero después de un punto. */
    private static boolean empiezaFrase(String texto, int donde) {
        String antes = texto.substring(0, donde).replaceAll("[\\s¡¿]+$", "");
        return antes.isEmpty() || ".!?".indexOf(antes.charAt(antes.length() - 1)) >= 0;
    }
}
