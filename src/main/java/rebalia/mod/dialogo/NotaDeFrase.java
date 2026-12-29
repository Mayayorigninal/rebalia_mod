package rebalia.mod.dialogo;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import rebalia.mod.datos.Hoja;

/**
 * Lo que alguien opina de una frase que oyó, haya cambiado la frase o no. El juego no la usa: es para quien después
 * escriba o corrija los diálogos, que con esto entiende qué estaba mal y por qué.
 *
 * @param id      para cambiarla si se vuelve a guardar lo mismo
 * @param quien   el nombre de quien dijo la frase
 * @param dicho   lo que se leyó, ya con sus huecos llenos
 * @param quedo   la frase corregida, o null si se dejó igual
 */
public record NotaDeFrase(String id, Origen origen, String quien, String frase, String dicho, String quedo, boolean noMeGusta,
                          List<Motivo> motivos, String nota, Situacion situacion, String anoto) {
    public static final int LARGO_MAXIMO = 500;
    public static final String ARCHIVO = "notas/frases.yml";
    private static final String CABEZA = """
            # Lo que se opinó de las frases desde el juego, y en qué momento se dijeron. El juego no lo usa: es para quien las reescriba.
            # «frase» es como está escrita, «dicho» lo que se leyó y «quedo» cómo se corrigió. Puedes borrar las que ya atendiste.
            notas:
            """;

    /** El archivo con esta nota. Si ya estaba, la reemplaza; las demás no se tocan. */
    public String en(String archivo) {
        String todo = archivo == null || archivo.isBlank() ? CABEZA : archivo.endsWith("\n") ? archivo : archivo + "\n";
        var laDeAntes = Pattern.compile("(?m)^  - id: " + Pattern.quote(id) + "\\n(?:    .*\\n)*").matcher(todo);
        return laDeAntes.replaceFirst("") + escrita();
    }

    private String escrita() {
        List<String> renglones = new ArrayList<>();
        renglones.add("  - id: " + id);
        renglon(renglones, "    ", "npc", quien);
        renglon(renglones, "    ", "c", origen.codigo());
        renglon(renglones, "    ", "m", origen.momento());
        renglon(renglones, "    ", "archivo", origen.archivo());
        renglon(renglones, "    ", "frase", frase);
        renglon(renglones, "    ", "dicho", dicho.equals(frase) ? "" : dicho);
        renglon(renglones, "    ", "quedo", quedo == null ? "" : quedo);
        if (noMeGusta) {
            renglones.add("    no_me_gusta: sí");
        }
        lista(renglones, "    ", "motivos", motivos.stream().map(uno -> uno.texto).toList());
        renglon(renglones, "    ", "nota", nota);
        lista(renglones, "    ", "antes", situacion.antes());
        lista(renglones, "    ", "estaba", situacion.estaba());
        lista(renglones, "    ", "porque", situacion.porque());
        renglon(renglones, "    ", "anoto", anoto);
        return String.join("\n", renglones) + "\n";
    }

    private static void renglon(List<String> renglones, String sangria, String campo, String texto) {
        if (!texto.isEmpty()) {
            renglones.add(sangria + campo + ": " + Hoja.citar(texto));
        }
    }

    private static void lista(List<String> renglones, String sangria, String campo, List<String> textos) {
        if (!textos.isEmpty()) {
            renglones.add(sangria + campo + ":");
            textos.forEach(uno -> renglones.add(sangria + "  - " + Hoja.citar(uno)));
        }
    }
}
