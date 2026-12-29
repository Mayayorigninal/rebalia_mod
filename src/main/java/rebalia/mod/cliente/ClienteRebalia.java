package rebalia.mod.cliente;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import rebalia.mod.RebaliaMod;
import rebalia.mod.Registros;
import rebalia.mod.celular.RedDelCelular;
import rebalia.mod.charla.Red;
import rebalia.mod.charla.RedDeCartas;
import rebalia.mod.charla.RedDeFrases;
import rebalia.mod.charla.RedDeVecinos;
import rebalia.mod.cliente.celular.Aplicaciones;
import rebalia.mod.cliente.celular.EnvioDeFotos;
import rebalia.mod.cliente.celular.EstadoDeLlamada;
import rebalia.mod.cliente.celular.Tonos;
import rebalia.mod.cliente.celular.Visor;
import rebalia.mod.cliente.celular.VisorDeFoto;
import rebalia.mod.cliente.editor.Mostrador;
import rebalia.mod.cliente.mercado.VentanaDeCajero;
import rebalia.mod.cliente.mercado.VentanaDeTienda;
import rebalia.mod.cliente.mercado.VentanaDelMercado;
import rebalia.mod.editor.RedDelEditor;
import rebalia.mod.entidad.NpcEntity;
import rebalia.mod.entidad.RedDePrendas;
import rebalia.mod.llamadas.RedDeLlamadas;
import rebalia.mod.mercado.RedDelMercado;
import rebalia.mod.social.RedDeFotos;
import rebalia.mod.social.RedDeMensajes;
import rebalia.mod.social.RedSocial;

/** La parte del mod que solo existe en la computadora de cada jugador. */
@Mod(value = RebaliaMod.ID, dist = Dist.CLIENT)
public final class ClienteRebalia {
    private static final int REVISAR_CADA = 10;

    /** Cuánto más debe alejarse alguien para perder los codos, y que no cambie a cada paso en el borde. */
    private static final double MARGEN = 2;

    private final Guardarropa guardarropa = new Guardarropa();
    private final Animaciones animaciones = new Animaciones();
    /** Los que hay cerca. Se vuelve a mirar dos veces por segundo. */
    private List<NpcEntity> npcs = List.of();
    private int ticks;

    public ClienteRebalia(IEventBus busDelMod, ModContainer contenedor) {
        contenedor.registerConfig(ModConfig.Type.CLIENT, AjustesDelCliente.ESPECIFICACION, RebaliaMod.ID + "/dibujo.toml");
        busDelMod.addListener((EntityRenderersEvent.RegisterRenderers evento) ->
                evento.registerEntityRenderer(Registros.NPC.get(), contexto -> new NpcRenderer(contexto, guardarropa, animaciones)));
        busDelMod.addListener((RegisterGuiLayersEvent evento) -> {
            evento.registerAbove(VanillaGuiLayers.CROSSHAIR,
                    ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, "visor"), Visor::dibujar);
            evento.registerAbove(VanillaGuiLayers.CROSSHAIR,
                    ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, "visor_foto"), VisorDeFoto::dibujar);
            evento.registerAbove(VanillaGuiLayers.CROSSHAIR,
                    ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, "llamada"), EstadoDeLlamada::dibujarAviso);
        });
        busDelMod.addListener((RegisterRenderBuffersEvent evento) -> evento.registerRenderBuffer(Atlas.TIPO));
        busDelMod.addListener((RegisterClientReloadListenersEvent evento) -> evento.registerReloadListener(
                (ResourceManagerReloadListener) recursos -> {
                    guardarropa.vaciar();
                    animaciones.leer(recursos);
                }));

        Red.alMostrar = VentanaDeDialogo::mostrar;
        RedDeCartas.alMostrar = VentanaDeCartas::mostrar;
        Red.alTerminar = VentanaDeDialogo::terminar;
        RedDeFrases.alPoderCorregir = VentanaDeDialogo::recibirCorregibles;
        RedDeFrases.alCorregir = VentanaDeFrases::alCorregir;
        RedDeVecinos.alSaberDeQuien = VentanaDeDialogo::recibirDeQuien;
        RedDeVecinos.alVerConocidos = VentanaDeHistorial::mostrarConocidos;
        RedDeVecinos.alVerHistorial = VentanaDeHistorial::mostrarHistorial;
        Red.alDecir = Globos::decir;
        Red.alQuerer = Corazon::llegar;
        RedDelEditor.alLlegar = Mostrador::recibir;
        RedDePrendas.alLlegar = Partes::recibir;
        RedDelCelular.alLlegar = Aplicaciones::recibir;
        RedSocial.alLlegar = Aplicaciones::recibir;
        RedDeFotos.alLlegar = Aplicaciones::recibir;
        RedDeMensajes.alLlegar = Aplicaciones::recibir;
        RedDeLlamadas.alLlegar = EstadoDeLlamada::recibir;
        RedDelMercado.alVerTienda = VentanaDeTienda::mostrar;
        RedDelMercado.alVerCajero = VentanaDeCajero::mostrar;
        RedDelMercado.alCerrar = VentanaDelMercado::terminar;

        IEventBus juego = NeoForge.EVENT_BUS;
        juego.addListener((RenderFrameEvent.Pre evento) -> guardarropa.nuevoCuadro());
        juego.addListener((RenderFrameEvent.Post evento) -> {
            VisorDeFoto.alTerminarCuadro();
        });
        juego.addListener((RenderGuiLayerEvent.Pre evento) -> {
            if (VisorDeFoto.estaActivo() && (evento.getName().equals(VanillaGuiLayers.HOTBAR)
                    || evento.getName().equals(VanillaGuiLayers.CROSSHAIR))) {
                evento.setCanceled(true);
            }
        });
        juego.addListener(ClienteRebalia::dibujarJuntos);
        juego.addListener((RenderLevelStageEvent evento) -> {
            if (evento.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
                VisorDeFoto.alDibujarElMundo(evento);
                EstadoDeLlamada.alDibujarElMundo();
            }
        });
        juego.addListener(Visor::alHacerClic);
        juego.addListener(VisorDeFoto::alHacerClic);
        juego.addListener((ClientTickEvent.Post evento) -> {
            Tonos.tick();
            VisorDeFoto.tick();
            EstadoDeLlamada.tick();
            elegirQuienSeDibuja();
        });
        juego.addListener((ClientPlayerNetworkEvent.LoggingOut evento) -> {
            VisorDeFoto.dejar();
            EstadoDeLlamada.limpiar();
            EnvioDeFotos.limpiar();
            Partes.olvidarLasDelServidor();
        });
    }

    /** Los cuerpos se juntan mientras se recorren las criaturas y aquí se dibujan todos, antes que el agua. */
    private static void dibujarJuntos(RenderLevelStageEvent evento) {
        if (evento.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            Minecraft.getInstance().renderBuffers().bufferSource().endBatch(Atlas.TIPO);
        }
    }

    /** La armadura de Minecraft no se dobla, así que quien la lleva tampoco. Un casco no estorba. */
    private static boolean llevaArmadura(NpcEntity npc) {
        return !npc.getItemBySlot(EquipmentSlot.CHEST).isEmpty() || !npc.getItemBySlot(EquipmentSlot.LEGS).isEmpty()
                || !npc.getItemBySlot(EquipmentSlot.FEET).isEmpty();
    }

    private void elegirQuienSeDibuja() {
        Minecraft juego = Minecraft.getInstance();
        if (juego.level == null || juego.player == null) {
            npcs = List.of();
            return;
        }
        Entity camara = juego.getCameraEntity() == null ? juego.player : juego.getCameraEntity();
        Globos.tick(camara);
        if (!juego.isPaused()) {
            Talleres.tick(npcs, camara, animaciones);
        }
        if (++ticks % REVISAR_CADA != 0) {
            return;
        }
        npcs = new ArrayList<>();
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
            NpcEntity npc = npcs.get(i);
            double cuadrado = npc.distanceToSqr(camara);
            npc.seDibuja = i < maximo && cuadrado < distancia * distancia;
            double codos = AjustesDelCliente.CODOS.get() + (npc.presencia().conCodos ? MARGEN : 0);
            npc.presencia().conCodos = AjustesDelCliente.CODOS.get() > 0 && cuadrado < codos * codos && !llevaArmadura(npc);
        }
    }
}
