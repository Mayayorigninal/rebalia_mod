package rebalia.mod;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@Mod(RebaliaMod.ID)
public final class RebaliaMod {
    public static final String ID = "rebalia_mod";

    public RebaliaMod(IEventBus busDelMod, ModContainer contenedor) {
        String version = contenedor.getModInfo().getVersion().toString();
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent evento) ->
                Comandos.registrar(evento.getDispatcher(), version));
    }
}
