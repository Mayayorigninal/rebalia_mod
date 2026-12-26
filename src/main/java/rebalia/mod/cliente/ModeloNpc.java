package rebalia.mod.cliente;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.Set;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.CrossbowItem;
import rebalia.mod.apariencia.Andar;
import rebalia.mod.apariencia.Compositor.Capa;
import rebalia.mod.entidad.Animo;
import rebalia.mod.entidad.Gesto;
import rebalia.mod.entidad.NpcEntity;
import rebalia.mod.entidad.Presencia;

/** El cuerpo de un jugador, con los gestos de cada NPC. Puede tener codos y rodillas, o no. */
final class ModeloNpc extends PlayerModel<NpcEntity> {
    private final Animaciones animaciones;
    /** En el orden de {@link Animacion#PARTES}. */
    private final ModelPart[] partes;
    /** La ropa de encima de codos y rodillas, en el mismo orden que ellos. */
    private final ModelPart[] ropa;
    private final boolean conCodos;
    private Guardarropa.Vestido vestido;
    /** Cuánto se dobla hacia adelante, sumando su forma de caminar y lo que hace. */
    private float inclinacion;

    ModeloNpc(ModelPart raiz, boolean brazosDelgados, Animaciones animaciones) {
        super(raiz, brazosDelgados);
        this.animaciones = animaciones;
        this.conCodos = rightArm.hasChild(CuerpoDoblado.PUNTA);
        this.partes = conCodos ? new ModelPart[] {head, rightArm, leftArm, rightLeg, leftLeg,
            punta(rightArm), punta(leftArm), punta(rightLeg), punta(leftLeg)}
                : new ModelPart[] {head, rightArm, leftArm, rightLeg, leftLeg};
        this.ropa = conCodos ? new ModelPart[] {punta(rightSleeve), punta(leftSleeve), punta(rightPants), punta(leftPants)}
                : new ModelPart[0];
    }

    private static ModelPart punta(ModelPart miembro) {
        return miembro.getChild(CuerpoDoblado.PUNTA);
    }

    /** Lo que se va a dibujar enseguida. Las capas vacías no se mandan a la tarjeta de video. */
    void ponerse(Guardarropa.Vestido nuevo) {
        vestido = nuevo;
        Set<Capa> capas = nuevo.capas();
        hat.visible = capas.contains(Capa.CABEZA);
        jacket.visible = capas.contains(Capa.CUERPO);
        rightSleeve.visible = capas.contains(Capa.BRAZO_DERECHO);
        leftSleeve.visible = capas.contains(Capa.BRAZO_IZQUIERDO);
        rightPants.visible = capas.contains(Capa.PIERNA_DERECHA);
        leftPants.visible = capas.contains(Capa.PIERNA_IZQUIERDA);
    }

    @Override
    public void setupAnim(NpcEntity npc, float paso, float rapidez, float edad, float giroCabeza, float inclinacion) {
        riding = npc.estaSentado();
        rightArmPose = conLaDerecha(npc);
        leftArmPose = npc.isBlocking() ? ArmPose.BLOCK : ArmPose.EMPTY;
        super.setupAnim(npc, paso, rapidez, edad, giroCabeza, inclinacion);
        head.zRot = 0;
        if (conCodos) {
            doblar(paso, rapidez);
            if (npc.isUsingItem()) {
                // Para tirar o cubrirse, los brazos van estirados.
                partes[5].xRot = 0;
                partes[6].xRot = 0;
            }
        }
        inclinacion = 0;
        if (npc.getPose() != Pose.SLEEPING) {
            andar(npc.apariencia().andar(), rapidez);
        }
        Presencia presencia = npc.presencia();
        float entrada = presencia.entrada(edad);
        if (entrada < 1) {
            gesto(npc, presencia.gestoAnterior(), presencia.segundosDelAnterior(edad), 1 - entrada);
        }
        gesto(npc, presencia.gesto(), presencia.segundos(edad), entrada);
        inclinar(inclinacion);
        cabeza(npc.apariencia().estatura());
        jacket.copyFrom(body);
        rightSleeve.copyFrom(rightArm);
        leftSleeve.copyFrom(leftArm);
        rightPants.copyFrom(rightLeg);
        leftPants.copyFrom(leftLeg);
        for (int i = 0; i < ropa.length; i++) {
            ropa[i].copyFrom(partes[partes.length - ropa.length + i]);
        }
    }

    /** Cómo sostiene un arco o una ballesta. Lo demás que lleva no cambia cómo pone el brazo. */
    private static ArmPose conLaDerecha(NpcEntity npc) {
        boolean ballesta = npc.getMainHandItem().getItem() instanceof CrossbowItem;
        if (npc.isUsingItem() && npc.getUsedItemHand() == InteractionHand.MAIN_HAND) {
            return ballesta ? ArmPose.CROSSBOW_CHARGE : ArmPose.BOW_AND_ARROW;
        }
        return ballesta && npc.animo() == Animo.PELEA ? ArmPose.CROSSBOW_HOLD : ArmPose.EMPTY;
    }

    private void gesto(NpcEntity npc, Gesto gesto, float segundos, float fuerza) {
        Animacion animacion = animaciones.de(gesto, npc.faena(), conCodos);
        if (animacion != null) {
            // Lo que trae en la derecha no se mueve al saludar o rascarse: usa la otra mano.
            boolean conLaOtra = !npc.getMainHandItem().isEmpty() && gesto != Gesto.TRABAJAR && gesto != Gesto.COMER;
            animacion.aplicar(partes, segundos, fuerza, conLaOtra);
            inclinacion += animacion.inclinacion(segundos) * fuerza;
        }
    }

    /** Su forma de caminar, sobre la de todos. */
    private void andar(Andar andar, float rapidez) {
        inclinacion = andar.inclinacion * Mth.DEG_TO_RAD;
        head.xRot += andar.cabeza * Mth.DEG_TO_RAD;
        rightArm.xRot *= andar.brazos;
        leftArm.xRot *= andar.brazos;
        if (!riding) {
            rightLeg.xRot *= andar.piernas;
            leftLeg.xRot *= andar.piernas;
        }
        if (conCodos) {
            float doblez = andar.codos * Mth.DEG_TO_RAD * Math.min(1, rapidez * 2);
            partes[5].xRot -= doblez;
            partes[6].xRot -= doblez;
        }
    }

    /** Dobla el cuerpo desde la cadera, que está doce pixeles bajo el cuello. */
    private void inclinar(float cuanto) {
        float seno = Mth.sin(cuanto);
        float coseno = Mth.cos(cuanto);
        body.xRot = cuanto;
        body.y = 12 - 12 * coseno;
        body.z = -12 * seno;
        head.y = body.y;
        head.z = body.z;
        for (ModelPart brazo : new ModelPart[] {rightArm, leftArm}) {
            brazo.y = 12 - 10 * coseno;
            brazo.z = -10 * seno;
        }
    }

    /** Lo que hacen codos y rodillas al caminar, al sentarse y al estar quieto. */
    private void doblar(float paso, float rapidez) {
        ModelPart codoDerecho = partes[5];
        ModelPart codoIzquierdo = partes[6];
        ModelPart rodillaDerecha = partes[7];
        ModelPart rodillaIzquierda = partes[8];
        for (int i = 5; i < 9; i++) {
            partes[i].setRotation(0, 0, 0);
        }
        codoDerecho.xRot = -0.12f - rapidez * 0.5f;
        codoIzquierdo.xRot = codoDerecho.xRot;
        if (riding) {
            // Los muslos al frente y las pantorrillas colgando.
            rightLeg.setRotation(-1.5f, 0.05f, 0);
            leftLeg.setRotation(-1.5f, -0.05f, 0);
            rodillaDerecha.xRot = 1.5f;
            rodillaIzquierda.xRot = 1.5f;
        } else {
            // Se dobla la pierna que va hacia adelante, como al dar un paso de verdad.
            float cuanto = Math.min(rapidez, 1) * 1.1f;
            rodillaDerecha.xRot = cuanto * Math.max(0, Mth.sin(paso * 0.6662f + 0.4f + Mth.PI));
            rodillaIzquierda.xRot = cuanto * Math.max(0, Mth.sin(paso * 0.6662f + 0.4f));
        }
    }

    /** Los niños tienen la cabeza más grande para su cuerpo. */
    private void cabeza(float estatura) {
        float tamano = Mth.clamp(1 + (0.9f - estatura) * 0.9f, 1, 1.35f);
        head.xScale = tamano;
        head.yScale = tamano;
        head.zScale = tamano;
        hat.copyFrom(head);
    }

    /** Lo que trae en la mano se mueve con el antebrazo. */
    @Override
    public void translateToHand(HumanoidArm lado, PoseStack pose) {
        super.translateToHand(lado, pose);
        if (conCodos) {
            ModelPart codo = partes[lado == HumanoidArm.RIGHT ? 5 : 6];
            pose.translate(codo.x / 16, codo.y / 16, codo.z / 16);
            pose.mulPose(Axis.ZP.rotation(codo.zRot));
            pose.mulPose(Axis.YP.rotation(codo.yRot));
            pose.mulPose(Axis.XP.rotation(codo.xRot));
            pose.translate(-codo.x / 16, -codo.y / 16, -codo.z / 16);
        }
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer salida, int luz, int efecto, int color) {
        super.renderToBuffer(pose, vestido.recorte().wrap(salida), luz, efecto, color);
    }
}
