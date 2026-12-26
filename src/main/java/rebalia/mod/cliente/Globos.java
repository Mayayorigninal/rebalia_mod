package rebalia.mod.cliente;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import rebalia.mod.charla.Red;
import rebalia.mod.entidad.NpcEntity;

/** Lo que un NPC dice, escrito en un globo de papel sobre su cabeza. */
final class Globos {
    private static final float ESCALA = 0.02f;
    private static final int ANCHO = 110;
    private static final int MARGEN = 5;
    private static final int RENGLON = 10;
    private static final double SE_LEE = 16;
    private static final int PAPEL = 0xFFF6EEDC;
    private static final int ORILLA = 0xFF5B4632;
    private static final int TINTA = 0xFF2B2118;
    /** Lo mínimo de luz, para que de noche se alcance a leer. */
    private static final int LUZ_MINIMA = 11;

    private static final List<NpcEntity> HABLANDO = new ArrayList<>();

    private Globos() {
    }

    /** Llegó algo que dice un NPC. */
    static void decir(Red.Decir mensaje) {
        var mundo = Minecraft.getInstance().level;
        if (mundo == null || !(mundo.getEntity(mensaje.quien()) instanceof NpcEntity npc)) {
            return;
        }
        npc.presencia().decir(mensaje.texto(), mensaje.ticks(), mensaje.como() == Red.Decir.SALUDO, mensaje.aQuien());
        if (mundo.getEntity(mensaje.aQuien()) instanceof NpcEntity otro) {
            otro.presencia().atender(npc.getId(), mensaje.ticks() + 15);
        }
        if (!HABLANDO.contains(npc)) {
            HABLANDO.add(npc);
        }
    }

    /** Solo se dibujan los de los más cercanos, para que no se encimen. */
    static void tick(Entity camara) {
        if (HABLANDO.isEmpty()) {
            return;
        }
        HABLANDO.removeIf(npc -> npc.isRemoved() || npc.level() != camara.level() || npc.presencia().dice() == null);
        HABLANDO.sort(Comparator.comparingDouble(npc -> npc.distanceToSqr(camara)));
        int maximo = AjustesDelCliente.GLOBOS.get();
        for (int i = 0; i < HABLANDO.size(); i++) {
            HABLANDO.get(i).presencia().conGlobo = i < maximo && HABLANDO.get(i).distanceToSqr(camara) < SE_LEE * SE_LEE;
        }
    }

    /** @param conNombre si su nombre también se ve, y el globo debe ir más arriba */
    static void dibujar(NpcEntity npc, float parcial, PoseStack pose, MultiBufferSource buffers, Quaternionf camara, int luz,
                        boolean conNombre) {
        var texto = npc.presencia().dice();
        if (texto == null || !npc.presencia().conGlobo) {
            return;
        }
        Font letra = Minecraft.getInstance().font;
        List<FormattedCharSequence> renglones = letra.split(texto, ANCHO);
        int ancho = renglones.stream().mapToInt(letra::width).max().orElse(0);
        float izquierda = -ancho / 2f - MARGEN;
        float derecha = ancho / 2f + MARGEN;
        float abajo = -6;
        float arriba = abajo - renglones.size() * RENGLON - MARGEN * 2 + 2;
        int brillo = LightTexture.pack(Math.max(LightTexture.block(luz), LUZ_MINIMA), LightTexture.sky(luz));

        pose.pushPose();
        pose.translate(0, npc.getBbHeight() + (conNombre ? 0.72 : 0.3), 0);
        pose.mulPose(camara);
        float escala = ESCALA * npc.presencia().globo(parcial);
        pose.scale(escala, -escala, escala);
        Matrix4f lugar = pose.last().pose();
        VertexConsumer fondo = buffers.getBuffer(RenderType.textBackground());
        caja(fondo, lugar, izquierda - 1, arriba - 1, derecha + 1, abajo + 1, -0.2f, ORILLA, brillo);
        // La punta, en escalones de un pixel como todo lo demás.
        for (int i = 0; i < 4; i++) {
            caja(fondo, lugar, i - 5, abajo + i, 5 - i, abajo + i + 2, -0.2f, ORILLA, brillo);
            caja(fondo, lugar, i - 4, abajo + i - 1, 4 - i, abajo + i + 1, 0.1f, PAPEL, brillo);
        }
        caja(fondo, lugar, izquierda, arriba, derecha, abajo, 0, PAPEL, brillo);
        pose.translate(0, 0, 0.3f);
        for (int i = 0; i < renglones.size(); i++) {
            var renglon = renglones.get(i);
            letra.drawInBatch(renglon, -letra.width(renglon) / 2f, arriba + MARGEN + i * RENGLON, TINTA, false, pose.last().pose(),
                    buffers, Font.DisplayMode.NORMAL, 0, brillo);
        }
        pose.popPose();
    }

    private static void caja(VertexConsumer salida, Matrix4f lugar, float x1, float y1, float x2, float y2, float z, int color, int luz) {
        salida.addVertex(lugar, x1, y1, z).setColor(color).setLight(luz);
        salida.addVertex(lugar, x1, y2, z).setColor(color).setLight(luz);
        salida.addVertex(lugar, x2, y2, z).setColor(color).setLight(luz);
        salida.addVertex(lugar, x2, y1, z).setColor(color).setLight(luz);
    }
}
