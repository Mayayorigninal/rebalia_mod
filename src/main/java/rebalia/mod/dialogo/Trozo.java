package rebalia.mod.dialogo;

import java.util.List;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * Un pedazo de lo que alguien acaba de decir, con lo que hace falta para corregirlo.
 *
 * @param original como está escrito, con sus huecos sin llenar
 * @param texto    lo mismo, ya corregido si alguien lo cambió
 * @param marcado  si alguien dijo que no le gusta
 * @param dicho    lo que se leyó
 * @param dentro   si va dentro de otro trozo, como lo que llena {hoy}
 * @param clase    si lo dice por él mismo o se lo contaron
 * @param razon    por qué dijo esa y no otra, o null si está escrita entera en un archivo
 * @param llenar   cómo se llenan sus huecos en esta plática
 */
public record Trozo(Origen origen, String original, String texto, boolean marcado, String dicho, boolean dentro, Parte.Clase clase, Razon razon,
                    UnaryOperator<String> llenar) {
    /** Lo que se lee al juntarlos. */
    public static String juntar(List<Trozo> trozos) {
        return trozos.stream().filter(uno -> !uno.dentro).map(Trozo::dicho).collect(Collectors.joining(" "));
    }

    /** El mismo, con lo que ahora diga esa frase. */
    public Trozo con(Correcciones correcciones) {
        return correcciones.trozo(origen, original, llenar, dentro).como(clase).por(razon);
    }

    Trozo como(Parte.Clase otra) {
        return otra == clase ? this : new Trozo(origen, original, texto, marcado, dicho, dentro, otra, razon, llenar);
    }

    Trozo por(Razon cual) {
        return new Trozo(origen, original, texto, marcado, dicho, dentro, clase, cual, llenar);
    }

    /** Lo mismo que {@link #juntar}, sin mezclar lo que le contaron con lo demás. */
    public static List<Parte> partes(List<Trozo> trozos) {
        return trozos.stream().filter(uno -> !uno.dentro).map(uno -> new Parte(uno.clase, uno.dicho, "")).toList();
    }
}
