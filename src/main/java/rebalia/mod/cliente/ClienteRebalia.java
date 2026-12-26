package rebalia.mod.cliente;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import rebalia.mod.RebaliaMod;
import rebalia.mod.Registros;
import rebalia.mod.charla.Red;
import rebalia.mod.entidad.NpcEntity;

/** La parte del mod que solo existe en la computadora de cada jugador. */
@Mod(value = RebaliaMod.ID, dist = Dist.CLIENT)
public final class ClienteRebalia {
    private static final int REVISAR_CADA = 10;

    private final Guardarropa guardarropa = new Guardarropa();
    private int ticks;

    public ClienteRebalia(IEventBus busDelMod, ModContainer contenedor) {
        contenedor.registerConfig(ModConfig.Type.CLIENT, AjustesDelCliente.ESPECIFICACION, RebaliaMod.ID + "/dibujo.toml");
        busDelMod.addListener((EntityRenderersEvent.RegisterRenderers evento) ->
                evento.registerEntityRenderer(Registros.NPC.get(), contexto -> new NpcRenderer(contexto, guardarropa)));
        busDelMod.addListener((RegisterRenderBuffersEvent evento) -> evento.registerRenderBuffer(Atlas.TIPO));
        busDelMod.addListener((RegisterClientReloadListenersEvent evento) -> evento.registerReloadListener(
                (ResourceManagerReloadListener) recursos -> guardarropa.vaciar()));

        Red.alMostrar = VentanaDeDialogo::mostrar;
        Red.alTerminar = VentanaDeDialogo::terminar;

        IEventBus juego = NeoForge.EVENT_BUS;
        juego.addListener((RenderFrameEvent.Pre evento) -> guardarropa.nuevoCuadro());
        juego.addListener(ClienteRebalia::dibujarJuntos);
        juego.addListener((ClientTickEvent.Post evento) -> elegirQuienSeDibuja());
    }

    /** Los cuerpos se juntan mientras se recorren las criaturas y aquí se dibujan todos, antes que el agua. */
    private static void dibujarJuntos(RenderLevelStageEvent evento) {
        if (evento.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            Minecraft.getInstance().renderBuffers().bufferSource().endBatch(Atlas.TIPO);
        }
    }

    private void elegirQuienSeDibuja() {
        Minecraft juego = Minecraft.getInstance();
        if (juego.level == null || juego.player == null || ++ticks % REVISAR_CADA != 0) {
            return;
        }
        Entity camara = juego.getCameraEntity() == null ? juego.player : juego.getCameraEntity();
        List<NpcEntity> npcs = new ArrayList<>();
        for (Entity criatura : juego.level.entitiesForRendering()) {
            if (criatura instanceof NpcEntity npc) {
                npcs.add(npc);
            }
        }
        int maximo = AjustesDelCliente.MAXIMO.get();
        double distancia = AjustesDelCliente.DISTANCIA.get();
        if (npcs.size() > maximo) {
            npcs.sort(Comparator.comparingDouble(npc -> npc.distanceToSqr(camara)));
        }
        for (int i = 0; i < npcs.size(); i++) {
            npcs.get(i).seDibuja = i < maximo && npcs.get(i).distanceToSqr(camara) < distancia * distancia;
        }
    }
}
