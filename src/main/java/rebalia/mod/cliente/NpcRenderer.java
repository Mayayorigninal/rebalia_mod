package rebalia.mod.cliente;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.Pose;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.entidad.NpcEntity;

/** Dibuja a los NPCs con el cuerpo de un jugador, vestidos por el {@link Guardarropa}. */
final class NpcRenderer extends LivingEntityRenderer<NpcEntity, ModeloNpc> {
    /** Lo mismo que Minecraft encoge a los jugadores. */
    private static final float ESCALA = 0.9375f;
    /** Cuánto baja el cuerpo al sentarse, para que la cadera quede a la altura del asiento. */
    private static final float BAJA_AL_SENTARSE = 0.62f;
    private static final int PARPADEO = 90;
    /** Bloques que sube el nombre para dejar lugar a lo que hace, y el tamaño de ese renglón. */
    private static final double RENGLON = 0.23;
    private static final int COLOR_DE_LO_QUE_HACE = 0xf0dcb4;
    private static final float LETRA_CHICA = 0.75f;

    private final Guardarropa guardarropa;
    private final ModeloNpc normal;
    private final ModeloNpc delgado;
    private final ModeloNpc normalConCodos;
    private final ModeloNpc delgadoConCodos;

    NpcRenderer(EntityRendererProvider.Context contexto, Guardarropa guardarropa, Animaciones animaciones) {
        super(contexto, new ModeloNpc(contexto.bakeLayer(ModelLayers.PLAYER), false, animaciones), 0.5f);
        this.guardarropa = guardarropa;
        this.normal = model;
        this.delgado = new ModeloNpc(contexto.bakeLayer(ModelLayers.PLAYER_SLIM), true, animaciones);
        this.normalConCodos = new ModeloNpc(CuerpoDoblado.crear(false), false, animaciones);
        this.delgadoConCodos = new ModeloNpc(CuerpoDoblado.crear(true), true, animaciones);
        addLayer(new HumanoidArmorLayer<>(this,
                new HumanoidArmorModel<>(contexto.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidArmorModel<>(contexto.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                contexto.getModelManager()));
        addLayer(new ItemInHandLayer<>(this, contexto.getItemInHandRenderer()));
    }

    @Override
    public boolean shouldRender(NpcEntity npc, Frustum vista, double x, double y, double z) {
        return npc.seDibuja && super.shouldRender(npc, vista, x, y, z);
    }

    @Override
    public void render(NpcEntity npc, float giro, float parcial, PoseStack pose, MultiBufferSource buffers, int luz) {
        Apariencia apariencia = npc.apariencia();
        Guardarropa.Vestido vestido = guardarropa.de(apariencia, tieneOjosCerrados(npc));
        if (vestido == null) {
            // Todavía se está vistiendo.
            return;
        }
        model = npc.presencia().conCodos ? apariencia.brazosDelgados() ? delgadoConCodos : normalConCodos
                : apariencia.brazosDelgados() ? delgado : normal;
        model.ponerse(vestido);
        pose.pushPose();
        if (npc.estaSentado()) {
            pose.translate(0, -BAJA_AL_SENTARSE * apariencia.estatura(), 0);
        }
        float brinco = apariencia.andar().brinco * Math.min(1, npc.walkAnimation.speed(parcial) * 2);
        pose.translate(0, brinco * Mth.abs(Mth.sin(npc.walkAnimation.position(parcial) * 0.6662f)), 0);
        super.render(npc, giro, parcial, pose, buffers, luz);
        boolean conNombre = shouldShowName(npc);
        boolean cambio = npc.presencia().quedaDeFlecha() > 0;
        if (cambio && !conNombre) {
            // Lo que uno hizo se nota aunque no esté viendo su nombre.
            Corazon.dibujar(npc, npc.getBbHeight() + 0.5, 0, parcial, pose, buffers, entityRenderDispatcher.cameraOrientation());
        }
        Globos.dibujar(npc, parcial, pose, buffers, entityRenderDispatcher.cameraOrientation(), luz, conNombre || cambio);
        pose.popPose();
    }

    private static boolean tieneOjosCerrados(NpcEntity npc) {
        // Los de las galerías del editor no llevan cuenta del tiempo y siempre tienen los ojos abiertos.
        return npc.hasPose(Pose.SLEEPING) || npc.tickCount > 0 && (npc.tickCount + npc.getId() * 31) % PARPADEO < 3;
    }

    @Override
    protected void scale(NpcEntity npc, PoseStack pose, float parcial) {
        Apariencia apariencia = npc.apariencia();
        float ancho = ESCALA * apariencia.ancho() * apariencia.estatura();
        pose.scale(ancho, ESCALA * apariencia.estatura(), ancho);
    }

    @Override
    protected RenderType getRenderType(NpcEntity npc, boolean visible, boolean traslucido, boolean brilla) {
        return visible ? Atlas.TIPO : super.getRenderType(npc, visible, traslucido, brilla);
    }

    @Override
    public ResourceLocation getTextureLocation(NpcEntity npc) {
        return Atlas.LUGAR;
    }

    @Override
    protected float getShadowRadius(NpcEntity npc) {
        return super.getShadowRadius(npc) * npc.apariencia().estatura();
    }

    /** Bajo su nombre, más chico, lo que está haciendo. */
    @Override
    protected void renderNameTag(NpcEntity npc, Component nombre, PoseStack pose, MultiBufferSource buffers, int luz, float parcial) {
        String hace = npc.queHace();
        double altura = npc.getAttachments().get(EntityAttachment.NAME_TAG, 0, npc.getViewYRot(parcial)).y + 0.5;
        Corazon.dibujar(npc, altura + (hace.isEmpty() ? 0 : RENGLON), getFont().width(nombre), parcial, pose, buffers,
                entityRenderDispatcher.cameraOrientation());
        if (hace.isEmpty()) {
            super.renderNameTag(npc, nombre, pose, buffers, luz, parcial);
            return;
        }
        pose.pushPose();
        pose.translate(0, RENGLON, 0);
        super.renderNameTag(npc, nombre, pose, buffers, luz, parcial);
        pose.popPose();
        // Se encoge alrededor de donde va escrito, que Minecraft pone medio bloque sobre la cabeza.
        pose.pushPose();
        pose.translate(0, altura, 0);
        pose.scale(LETRA_CHICA, LETRA_CHICA, LETRA_CHICA);
        pose.translate(0, -altura, 0);
        super.renderNameTag(npc, Component.literal(hace).withColor(COLOR_DE_LO_QUE_HACE), pose, buffers, luz, parcial);
        pose.popPose();
    }

    /** El nombre solo se ve al apuntarle, para no llenar la pantalla en una plaza. */
    @Override
    protected boolean shouldShowName(NpcEntity npc) {
        return Minecraft.getInstance().crosshairPickEntity == npc && super.shouldShowName(npc);
    }
}
