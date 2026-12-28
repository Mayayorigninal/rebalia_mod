package rebalia.mod.mente;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import rebalia.mod.datos.Parecidos;

/**
 * Lo que está escrito en mente/ y comparte todo el pueblo.
 *
 * @param hechos  lo que puede pasar
 * @param valores lo que a alguien le puede importar, y cómo se dice: «familia» es «su familia»
 * @param fes     en qué se puede creer
 * @param acciones lo que un jugador le puede hacer a alguien, en el orden del menú
 */
public record Costumbres(Map<String, Hecho> hechos, Map<String, String> valores, Map<String, Fe> fes, Map<String, AccionDelMenu> acciones) {
    static final Costumbres NINGUNA = new Costumbres(Map.of(), Map.of(), Map.of(), Map.of());

    /** Los valores que nombra un suceso o una fe y no están en valores.yml. */
    public List<String> faltantes() {
        List<String> faltan = new ArrayList<>();
        hechos.values().forEach(uno -> faltan(faltan, "el suceso «" + uno.id() + "»", uno.valores().keySet()));
        fes.values().forEach(una -> faltan(faltan, "la fe «" + una.id() + "»", una.capa().valores().keySet()));
        for (AccionDelMenu una : acciones.values()) {
            String quien = "la acción «" + una.id() + "»";
            Set<String> suyos = new TreeSet<>(una.inclina().keySet());
            suyos.removeAll(Rasgo.nombres());
            faltan(faltan, quien, suyos);
            una.deja().values().stream().filter(suceso -> !hechos.containsKey(suceso))
                    .forEach(suceso -> faltan.add("en " + quien + ", no existe el suceso «" + suceso + "»" + Parecidos.pista(suceso, hechos.keySet())));
        }
        return faltan;
    }

    private void faltan(List<String> faltan, String quien, Set<String> nombra) {
        nombra.stream().filter(uno -> !valores.containsKey(uno)).forEach(uno -> faltan.add("en " + quien + ", " + LectorDeCaracter.revisar(uno, valores.keySet())));
    }

    /** La fe de casi todos, o null si no hay. */
    Fe principal() {
        return fes.values().stream().filter(Fe::principal).min((a, b) -> a.id().compareTo(b.id())).orElse(null);
    }
}
