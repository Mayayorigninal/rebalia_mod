package rebalia.mod.dialogo;

import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Saca las etiquetas («tags: ["una", "otra"]») de un archivo de misiones de FTB Quests. */
public final class EtiquetasDeFtb {
    private static final Pattern LISTA = Pattern.compile("(?:^|[\\s{,])\"?tags\"?\\s*:\\s*\\[([^\\]]*)]");
    private static final Pattern UNA = Pattern.compile("\"([^\"]+)\"");

    private EtiquetasDeFtb() {
    }

    public static Set<String> en(String texto) {
        Set<String> todas = new TreeSet<>();
        Matcher listas = LISTA.matcher(texto);
        while (listas.find()) {
            UNA.matcher(listas.group(1)).results().forEach(una -> todas.add(una.group(1)));
        }
        return todas;
    }
}
