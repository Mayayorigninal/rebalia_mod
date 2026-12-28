package rebalia.mod.dialogo;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import rebalia.mod.datos.Campos;
import rebalia.mod.datos.Nodo;
import rebalia.mod.mente.Resultado;

/**
 * Lo que dicen todos los que tienen mente.
 *
 * @param repertorio sus frases, según lo que sienten
 * @param platicas   lo que se dicen dos vecinos según cómo salió su plática
 */
public record LoQueDicen(Repertorio repertorio, Map<Resultado, List<List<String>>> platicas) {
    /** Lee un archivo como los de repertorios/, con «platicas» además. */
    public static LoQueDicen leer(String id, Campos campos) {
        Repertorio repertorio = LectorDeRepertorio.leer(id, campos);
        Map<Resultado, List<List<String>>> platicas = new EnumMap<>(Resultado.class);
        Campos suyas = campos.dentro("platicas");
        for (Resultado cual : Resultado.values()) {
            Nodo lista = suyas == null ? null : suyas.nodo(cual.nombre());
            if (lista == null) {
                continue;
            }
            if (!lista.esLista() || !lista.lista().stream().allMatch(una -> una.esLista() && una.lista().size() > 1)) {
                campos.error(lista.linea(), "«" + cual.nombre() + "» es una lista de pláticas, como «- [\"¿Supiste? {chisme}\", \"¡No!\"]»");
                continue;
            }
            platicas.put(cual, lista.lista().stream().map(una -> una.lista().stream().map(linea ->
                    Textos.revisar(linea.texto().strip(), linea.linea(), campos, repertorio == null ? new Menciones() : repertorio.menciones(),
                            Set.of("npc", "vecino", "chisme"))).toList()).toList());
        }
        if (suyas != null) {
            suyas.cerrar();
        }
        campos.cerrar();
        return new LoQueDicen(repertorio == null ? new Repertorio(id, campos.archivo(), List.of(), List.of(), List.of(), List.of(), new Menciones())
                : repertorio, platicas);
    }
}
