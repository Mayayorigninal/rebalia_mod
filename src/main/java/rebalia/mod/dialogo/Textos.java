package rebalia.mod.dialogo;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import rebalia.mod.datos.Campos;

/** Los huecos que se llenan al hablar: {jugador}, {npc}, {monedas} y {cuenta:clave}. */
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
                        : hueco.group();
            };
            return Matcher.quoteReplacement(valor);
        });
    }
}
