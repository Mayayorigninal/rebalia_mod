package rebalia.mod.cliente;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;
import rebalia.mod.RebaliaMod;
import rebalia.mod.datos.Faena;
import rebalia.mod.entidad.Gesto;

/**
 * Las animaciones de los gestos. Un paquete de recursos puede traer otras en el mismo lugar. A quien está lejos no se le
 * doblan los codos; si un gesto se ve mal así, lleva otra versión que se llama igual y termina en «_de_lejos».
 */
final class Animaciones {
    private static final Logger REGISTRO = LogUtils.getLogger();
    private static final ResourceLocation ARCHIVO = ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, "animaciones/npc.json");

    /** Lo que agrega al nombre la que se usa de lejos. */
    private static final String DE_LEJOS = "_de_lejos";

    private Map<String, Animacion> todas = Map.of();

    /** La de ese gesto, o null si no tiene. Al trabajar depende de la faena, como «trabajar_barrer». */
    Animacion de(Gesto gesto, Faena faena, boolean conCodos) {
        String nombre = gesto.nombre();
        if (gesto == Gesto.TRABAJAR && todas.containsKey(nombre + "_" + faena.nombre())) {
            nombre += "_" + faena.nombre();
        }
        Animacion deLejos = conCodos ? null : todas.get(nombre + DE_LEJOS);
        return deLejos != null ? deLejos : todas.get(nombre);
    }

    void leer(ResourceManager recursos) {
        Map<String, Animacion> leidas = new HashMap<>();
        try (Reader texto = recursos.openAsReader(ARCHIVO)) {
            JsonObject escritas = JsonParser.parseReader(texto).getAsJsonObject().getAsJsonObject("animations");
            for (String nombre : escritas.keySet()) {
                Animacion animacion = una(escritas, nombre);
                if (animacion != null) {
                    leidas.put(nombre, animacion);
                }
            }
        } catch (Exception error) {
            REGISTRO.error("No se pudieron leer las animaciones de {}: {}", ARCHIVO, error.toString());
        }
        todas = leidas;
    }

    private static Animacion una(JsonObject escritas, String nombre) {
        try {
            return Animacion.leer(escritas.getAsJsonObject(nombre));
        } catch (RuntimeException error) {
            REGISTRO.error("La animación «{}» de {} está mal escrita y no se verá: {}", nombre, ARCHIVO, error.toString());
            return null;
        }
    }
}
