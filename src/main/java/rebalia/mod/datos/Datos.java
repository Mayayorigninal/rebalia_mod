package rebalia.mod.datos;

import java.util.List;
import java.util.Map;
import rebalia.mod.casas.Casas;
import rebalia.mod.casas.Mueble;
import rebalia.mod.dialogo.Carta;
import rebalia.mod.dialogo.Correcciones;
import rebalia.mod.dialogo.Dialogo;
import rebalia.mod.dialogo.Repertorio;
import rebalia.mod.dinero.Tienda;

/**
 * Todo lo que se leyó de la carpeta del servidor. No cambia: al recargar se crea otro.
 *
 * @param archivos lo leído de cada archivo sano, para seguir usándolo si después alguien lo rompe
 */
public record Datos(Caminos caminos, Map<String, Agenda> agendas, Map<String, Dia> dias, Map<String, Dialogo> dialogos,
                    Map<String, Repertorio> repertorios, Map<String, Tienda> tiendas, Map<String, Carta> cartas,
                    Map<String, Ficha> fichas, Casas casas, Map<String, Mueble> bloques, Puestos puestos, Reglas reglas,
                    Ropero.Prendas prendas, Map<String, Guardada> apariencias, Map<String, Object> archivos) {
    public static final Datos VACIOS = new Datos(Caminos.VACIOS, Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of(),
            Casas.NINGUNA, Map.of(), new Puestos(Map.of()), Reglas.delMod(), Ropero.Prendas.NINGUNA, Map.of(), Map.of());

    /** Los mismos, con esas frases corregidas y no otras. */
    public Datos con(Correcciones correcciones) {
        return new Datos(caminos, agendas, dias, dialogos, repertorios, tiendas, cartas, fichas, casas, bloques, puestos, reglas.con(correcciones),
                prendas, apariencias, archivos);
    }

    /** En qué archivo de caminos/ está escrito ese punto, o null si no existe. */
    public String archivoDelPunto(String nombre) {
        return archivos.entrySet().stream()
                .filter(par -> par.getValue() instanceof Archivos.Mapa mapa && mapa.puntos().containsKey(nombre))
                .map(Map.Entry::getKey).findFirst().orElse(null);
    }

    /** En qué archivo de npcs/ está escrito. */
    public String archivoDelNpc(String id) {
        return archivos.values().stream().filter(uno -> uno instanceof Archivos.Npc npc && npc.id().equals(id))
                .map(uno -> ((Archivos.Npc) uno).archivo()).findFirst().orElse("npcs/" + id + ".yml");
    }

    public List<String> archivosDeCaminos() {
        return archivos.entrySet().stream().filter(par -> par.getValue() instanceof Archivos.Mapa)
                .map(Map.Entry::getKey).sorted().toList();
    }

    /** Lo que salió de leer la carpeta: los datos que se pueden usar y todo lo que estaba mal. */
    public record Lectura(Datos datos, List<Problema> problemas) {
        public long graves() {
            return problemas.stream().filter(Problema::grave).count();
        }
    }
}
