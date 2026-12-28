package rebalia.mod.casas;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import rebalia.mod.datos.Faena;
import rebalia.mod.datos.Parecidos;
import rebalia.mod.datos.Problema;

/** Quién duerme, come y trabaja dónde. Sale siempre igual con los mismos archivos: por orden de id, y respetando lo escrito a mano. */
public final class Reparto {
    /**
     * Alguien que dice dónde vive o dónde trabaja.
     *
     * @param lugares los que ya dice su archivo, que ganan
     * @param faena   cómo trabaja según su archivo o su ropa
     */
    public record Vecino(String id, String archivo, String vive, int lineaVive, String trabaja, int lineaTrabaja, Map<String, String> lugares, Faena faena) {
    }

    private final Map<String, Casa> casas;
    private final Consumer<Problema> problemas;
    private final Set<String> ocupados = new HashSet<>();

    private Reparto(Map<String, Casa> casas, Consumer<Problema> problemas) {
        this.casas = casas;
        this.problemas = problemas;
    }

    public static Casas hacer(Map<String, Casa> casas, Collection<Vecino> vecinos, Consumer<Problema> problemas) {
        var reparto = new Reparto(casas, problemas);
        vecinos.forEach(uno -> reparto.ocupados.addAll(uno.lugares.values()));
        Map<String, Casas.Hogar> hogares = new TreeMap<>();
        // Primero quien sí sabe hacer ese trabajo, para que el horno le toque al panadero.
        List<Vecino> enOrden = vecinos.stream().sorted(Comparator.comparing((Vecino uno) -> reparto.suPuesto(uno) ? 0 : 1).thenComparing(Vecino::id)).toList();
        enOrden.forEach(uno -> hogares.put(uno.id, reparto.hogar(uno)));
        reparto.sobrados(vecinos);
        return new Casas(casas, hogares);
    }

    private boolean suPuesto(Vecino uno) {
        Casa donde = uno.trabaja == null ? null : casas.get(uno.trabaja);
        return donde != null && donde.puestos().stream().anyMatch(puesto -> puesto.de() != null && Faena.delOficio(puesto.de()) == uno.faena);
    }

    private Casas.Hogar hogar(Vecino uno) {
        Map<String, String> lugares = new HashMap<>();
        Casa casa = buscar(uno, uno.vive, uno.lineaVive, "vive");
        if (casa != null) {
            lugares.put("casa", casa.id());
            lugares.put("cama", uno.lugares.containsKey("cama") ? uno.lugares.get("cama") : libre(casa, "cama", casa.camas(), null));
            lugares.put("mesa", uno.lugares.containsKey("mesa") ? uno.lugares.get("mesa") : libre(casa, "asiento", casa.asientos(), null));
        }
        Casa taller = buscar(uno, uno.trabaja, uno.lineaTrabaja, "trabaja");
        String oficio = null;
        if (taller != null) {
            String puesto = uno.lugares.containsKey("trabajo") ? uno.lugares.get("trabajo") : libre(taller, "puesto", taller.puestos(), uno.faena);
            lugares.put("trabajo", puesto);
            for (int i = 0; i < taller.puestos().size(); i++) {
                oficio = taller.punto("puesto", i).equals(puesto) ? taller.puestos().get(i).de() : oficio;
            }
        }
        return new Casas.Hogar(casa == null ? null : casa.id(), taller == null ? null : taller.id(), Map.copyOf(lugares), oficio);
    }

    private Casa buscar(Vecino uno, String cual, int linea, String campo) {
        if (cual == null || casas.containsKey(cual)) {
            return cual == null ? null : casas.get(cual);
        }
        problemas.accept(new Problema(uno.archivo, linea, "«" + campo + ": " + cual + "»: no existe esa casa" + Parecidos.pista(cual, casas.keySet())
                + ". Se escriben en casas/, o se hacen con una foto a su puerta", false));
        return null;
    }

    /** Uno que nadie usa. Si ya no hay, el centro de la casa, para que no se le encime a otro. */
    private String libre(Casa casa, String mueble, List<Casa.Sitio> cuales, Faena faena) {
        List<String> libres = new ArrayList<>();
        for (int i = 0; i < cuales.size(); i++) {
            String punto = casa.punto(mueble, i);
            if (!ocupados.contains(punto)) {
                boolean esSuyo = faena != null && cuales.get(i).de() != null && Faena.delOficio(cuales.get(i).de()) == faena;
                libres.add(esSuyo ? 0 : libres.size(), punto);
            }
        }
        if (libres.isEmpty()) {
            return casa.id();
        }
        ocupados.add(libres.getFirst());
        return libres.getFirst();
    }

    private void sobrados(Collection<Vecino> vecinos) {
        for (Casa casa : casas.values()) {
            List<Vecino> suyos = vecinos.stream().filter(uno -> casa.id().equals(uno.vive) && !uno.lugares.containsKey("cama")).toList();
            if (suyos.size() > casa.cupo()) {
                problemas.accept(new Problema(casa.archivo(), casa.linea(), "en la casa «" + casa.id() + "» viven " + suyos.size() + " y hay "
                        + casa.cupo() + (casa.cupo() == 1 ? " cama" : " camas") + ". Pon más camas y tómale otra foto a la puerta, o cambia a alguien de casa", false));
            }
        }
    }
}
