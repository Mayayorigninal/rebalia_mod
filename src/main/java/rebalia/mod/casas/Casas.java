package rebalia.mod.casas;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Todas las casas y a quién le tocó cada cama. */
public record Casas(Map<String, Casa> todas, Map<String, Hogar> hogares) {
    public static final Casas NINGUNA = new Casas(Map.of(), Map.of());

    /**
     * Lo que le tocó a alguien.
     *
     * @param vive    el id de su casa, o null
     * @param trabaja el id de donde trabaja, o null
     * @param lugares qué punto del mapa es «cama», «mesa» y «trabajo» en su agenda
     * @param oficio  el de su puesto, o null
     */
    public record Hogar(String vive, String trabaja, Map<String, String> lugares, String oficio) {
        public static final Hogar NINGUNO = new Hogar(null, null, Map.of(), null);
    }

    public Hogar de(String npc) {
        return hogares.getOrDefault(npc, Hogar.NINGUNO);
    }

    public List<String> vivenEn(String casa) {
        return new TreeMap<>(hogares).entrySet().stream().filter(par -> casa.equals(par.getValue().vive())).map(Map.Entry::getKey).toList();
    }

    public List<String> trabajanEn(String casa) {
        return new TreeMap<>(hogares).entrySet().stream().filter(par -> casa.equals(par.getValue().trabaja())).map(Map.Entry::getKey).toList();
    }

    /** Las que tienen camas libres. */
    public List<Casa> conCupo() {
        return todas.values().stream().filter(casa -> casa.cupo() > vivenEn(casa.id()).size()).toList();
    }
}
