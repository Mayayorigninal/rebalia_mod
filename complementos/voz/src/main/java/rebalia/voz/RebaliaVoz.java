package rebalia.voz;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Copia en cada tick quién está en una llamada, para que el hilo de la voz lo lea sin tocar el juego. */
@Mod("rebalia_voz")
public final class RebaliaVoz {
    /** Los números que Rebalia Mod anota en cada jugador. */
    private static final String HABLA = "rebalia_mod_llamada";
    private static final String OYE = "rebalia_mod_oye";

    private static volatile Map<UUID, EnLlamada> llamadas = Map.of();

    public RebaliaVoz() {
        NeoForge.EVENT_BUS.addListener(RebaliaVoz::enCadaTick);
    }

    static Map<UUID, EnLlamada> llamadas() {
        return llamadas;
    }

    private static void enCadaTick(ServerTickEvent.Post evento) {
        Map<UUID, EnLlamada> ahora = new HashMap<>();
        for (ServerPlayer jugador : evento.getServer().getPlayerList().getPlayers()) {
            CompoundTag datos = jugador.getPersistentData();
            int oye = datos.getInt(OYE);
            if (oye != 0) {
                ahora.put(jugador.getUUID(), new EnLlamada(datos.getInt(HABLA), oye, jugador.level().dimension(),
                        jugador.getX(), jugador.getY(), jugador.getZ()));
            }
        }
        llamadas = ahora;
    }
}
