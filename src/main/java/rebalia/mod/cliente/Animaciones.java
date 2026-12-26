package rebalia.mod.cliente;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.Reader;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;
import rebalia.mod.RebaliaMod;
import rebalia.mod.entidad.Gesto;

/**
 * Las animaciones de los gestos. Un paquete de recursos puede traer otras en el mismo lugar. A quien está lejos no se le
 * doblan los codos; si un gesto se ve mal así, lleva otra versión que se llama igual y termina en «_de_lejos».
 */
final class Animaciones {
    private static final Logger REGISTRO = LogUtils.getLogger();
    private static final ResourceLocation ARCHIVO = ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, "animaciones/npc.json");

    private Map<Gesto, Animacion> deCerca = new EnumMap<>(Gesto.class);
    private Map<Gesto, Animacion> deLejos = new EnumMap<>(Gesto.class);

    /** La de ese gesto, o null si no tiene. */
    Animacion de(Gesto gesto, boolean conCodos) {
        return (conCodos ? deCerca : deLejos).get(gesto);
    }

    void leer(ResourceManager recursos) {
        Map<Gesto, Animacion> cerca = new EnumMap<>(Gesto.class);
        Map<Gesto, Animacion> lejos = new EnumMap<>(Gesto.class);
        try (Reader texto = recursos.openAsReader(ARCHIVO)) {
            JsonObject escritas = JsonParser.parseReader(texto).getAsJsonObject().getAsJsonObject("animations");
            for (Gesto gesto : Gesto.values()) {
                Animacion normal = una(escritas, gesto.nombre());
                Animacion otra = una(escritas, gesto.nombre() + "_de_lejos");
                if (normal != null) {
                    cerca.put(gesto, normal);
                    lejos.put(gesto, otra == null ? normal : otra);
                }
            }
        } catch (Exception error) {
            REGISTRO.error("No se pudieron leer las animaciones de {}: {}", ARCHIVO, error.toString());
        }
        deCerca = cerca;
        deLejos = lejos;
    }

    private static Animacion una(JsonObject escritas, String nombre) {
        try {
            return escritas.has(nombre) ? Animacion.leer(escritas.getAsJsonObject(nombre)) : null;
        } catch (RuntimeException error) {
            REGISTRO.error("La animación «{}» de {} está mal escrita y no se verá: {}", nombre, ARCHIVO, error.toString());
            return null;
        }
    }
}
