package rebalia.mod.cliente;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Set;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import rebalia.mod.apariencia.Compositor.Capa;
import rebalia.mod.entidad.NpcEntity;

/** El cuerpo de un jugador, con las posturas de lo que hace cada NPC. */
final class ModeloNpc extends PlayerModel<NpcEntity> {
    /** Un ciclo de trabajo: unos segundos moviendo el brazo y otros de descanso. */
    private static final float CICLO = 130;
    private static final float TRABAJA = 85;

    private Guardarropa.Vestido vestido;

    ModeloNpc(ModelPart raiz, boolean brazosDelgados) {
        super(raiz, brazosDelgados);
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
        super.setupAnim(npc, paso, rapidez, edad, giroCabeza, inclinacion);
        float tiempo = edad + npc.getId() * 37;
        switch (npc.actividad()) {
            case TRABAJAR -> trabajar(tiempo);
            case COMER -> comer(tiempo);
            default -> { }
        }
        rightSleeve.copyFrom(rightArm);
        leftSleeve.copyFrom(leftArm);
        cabeza(npc.apariencia().estatura());
    }

    private void trabajar(float tiempo) {
        float momento = tiempo % CICLO;
        if (momento < TRABAJA) {
            // Empieza y termina despacio, para que el brazo no brinque.
            float fuerza = Mth.clamp(Math.min(momento, TRABAJA - momento) / 8, 0, 1);
            rightArm.xRot = Mth.lerp(fuerza, rightArm.xRot, -0.9f + Mth.sin(tiempo * 0.35f) * 0.45f);
            rightArm.yRot = -0.15f * fuerza;
        }
    }

    private void comer(float tiempo) {
        float momento = tiempo % CICLO;
        if (momento < TRABAJA) {
            float fuerza = Mth.clamp(Math.min(momento, TRABAJA - momento) / 8, 0, 1);
            rightArm.xRot = Mth.lerp(fuerza, rightArm.xRot, -1.75f + Mth.sin(tiempo * 0.9f) * 0.1f);
            rightArm.yRot = -0.5f * fuerza;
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

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer salida, int luz, int efecto, int color) {
        super.renderToBuffer(pose, vestido.recorte().wrap(salida), luz, efecto, color);
    }
}
