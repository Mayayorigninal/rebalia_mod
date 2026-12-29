package rebalia.mod.dialogo;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Las piezas de un archivo, o de todos juntos, por momento. */
public record Piezas(String id, String archivo, Map<String, List<Pieza>> porMomento, Menciones menciones) implements Escrito {
    /**
     * Una frase que viene al caso, tal como está escrita, y cuántas cosas cumple.
     *
     * @param si    lo que pide
     * @param entre cuántas venían igual de bien al caso; se sabe al escogerla
     */
    record Opcion(Origen origen, String texto, double puntos, boolean unica, Condicion si, int entre) {
        Opcion entre(int cuantas) {
            return new Opcion(origen, texto, puntos, unica, si, cuantas);
        }
    }

    public List<Pieza> de(String momento) {
        return porMomento.getOrDefault(momento, List.of());
    }

    public static Piezas juntar(Collection<Piezas> archivos) {
        Map<String, List<Pieza>> todas = new HashMap<>();
        for (Piezas uno : archivos) {
            uno.porMomento.forEach((momento, suyas) -> todas.computeIfAbsent(momento, nuevo -> new ArrayList<>()).addAll(suyas));
        }
        return new Piezas("", "", todas, new Menciones());
    }

    /** Lo que se puede decir en ese momento, contando solo las frases cuyos huecos se pueden llenar. */
    List<Opcion> queVienenAlCaso(String momento, Contexto contexto, boolean mujer) {
        List<Opcion> todas = new ArrayList<>();
        for (Pieza una : de(momento)) {
            if (una.si().seCumple(contexto)) {
                for (String texto : una.para(mujer)) {
                    if (Textos.sePuedeLlenar(texto, contexto)) {
                        todas.add(new Opcion(una.origen(), texto, una.si().peso(), una.unica(), una.si(), 0));
                    }
                }
            }
        }
        return todas;
    }
}
