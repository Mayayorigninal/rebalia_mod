package rebalia.mod.dialogo;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Los huecos que se llenan al hablar: {jugador}, {npc} y {cuenta:clave}. */
public final class Textos {
    /** No confunde las llaves de un comando, como {"text":"hola"}, con un hueco. */
    static final Pattern HUECO = Pattern.compile("\\{(\\p{L}(?:[^{}\"]|\\{npc})*)}");
    static final String CUENTA = "cuenta:";

    private Textos() {
    }

    /** Para lo que se lee: {npc} es su nombre. */
    public static String llenar(String texto, Contexto contexto) {
        return llenar(texto, contexto, contexto.jugador(), contexto.nombreDelNpc());
    }

    /** Para claves y comandos: {npc} es su id. */
    public static String clave(String texto, Contexto contexto) {
        return llenar(texto, contexto, contexto.jugadorEnComandos(), contexto.npc());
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
                default -> nombre.startsWith(CUENTA)
                        ? Long.toString(contexto.memoria().valor(nombre.substring(CUENTA.length()).replace("{npc}", contexto.npc())))
                        : hueco.group();
            };
            return Matcher.quoteReplacement(valor);
        });
    }
}
