package rebalia.mod.dialogo;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Los nombres de otras cosas que usa un diálogo o un repertorio, con su línea, para revisar después que existan. */
public final class Menciones {
    public enum Tipo { LEE, ANOTA, PUNTO, NPC, DIA, OBJETO, ETIQUETA_DE_OBJETO, SONIDO, COMANDO, LOGRO, TIENDA, PAGO, MISION, INICIA, CARTA, CRIATURA,
        ETIQUETA_DE_CRIATURA, HECHO, FE, ACCION }

    public record Mencion(Tipo tipo, String nombre, int linea) {
    }

    private final List<Mencion> todas = new ArrayList<>();

    public void agregar(Tipo tipo, String nombre, int linea) {
        todas.add(new Mencion(tipo, nombre, linea));
    }

    public Stream<Mencion> de(Tipo tipo) {
        return todas.stream().filter(mencion -> mencion.tipo() == tipo);
    }
}
