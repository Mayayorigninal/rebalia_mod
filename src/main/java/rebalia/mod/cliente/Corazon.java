package rebalia.mod.cliente;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import rebalia.mod.charla.Corazones;
import rebalia.mod.charla.Red;
import rebalia.mod.entidad.NpcEntity;

/** El corazón junto al nombre de un NPC: se llena con su aprecio, se rompe con su rencor, y una flecha dice si va subiendo. */
final class Corazon {
    private static final String[] FORMA = {
            ".XX...XX.",
            "XXXX.XXXX",
            "XXXXXXXXX",
            "XXXXXXXXX",
            ".XXXXXXX.",
            "..XXXXX..",
            "...XXX...",
            "....X...."};
    /** Por dónde se parte cuando hay rencor. */
    private static final String[] GRIETA = {
            ".........",
            ".........",
            "....X....",
            "...X.....",
            "....X....",
            ".....X...",
            "....X....",
            "........."};
    private static final String[] FLECHA = {
            "..X..",
            ".XXX.",
            "XXXXX",
            "..X..",
            "..X.."};
    private static final int LLENO = 0xFFE0434F;
    private static final int VACIO = 0xFF5A4A4C;
    private static final int ROTO = 0xFF6A5C8C;
    private static final int RAJA = 0xFF1C1626;
    private static final int SUBE = 0xFF7BD26A;
    private static final int BAJA = 0xFFD9774F;
    /** Lo que dura la flecha, y cuánto tarda en irse. */
    private static final int SE_VE = 160;
    private static final int SE_VA = 20;

    private Corazon() {
    }

    static void llegar(Red.Corazon mensaje) {
        var mundo = Minecraft.getInstance().level;
        if (mundo != null && mundo.getEntity(mensaje.quien()) instanceof NpcEntity npc) {
            npc.presencia().querer(mensaje.nivel(), mensaje.flecha(), SE_VE);
        }
    }

    /**
     * @param altura  a la que va escrito su nombre, en bloques
     * @param ancho   del nombre, en pixeles de letra, o 0 si no se ve
     */
    static void dibujar(NpcEntity npc, double altura, int ancho, float parcial, PoseStack pose, MultiBufferSource buffers, Quaternionf camara) {
        Integer nivel = npc.presencia().aprecio();
        if (nivel == null) {
            return;
        }
        pose.pushPose();
        pose.translate(0, altura, 0);
        pose.mulPose(camara);
        pose.scale(0.025f, -0.025f, 0.025f);
        Matrix4f lugar = pose.last().pose();
        VertexConsumer salida = buffers.getBuffer(RenderType.textBackground());
        float x = ancho == 0 ? -7 : -ancho / 2f - 13;
        int alto = FORMA.length;
        for (int y = 0; y < alto; y++) {
            // Se llena de abajo hacia arriba.
            boolean lleno = nivel > 0 && (alto - y) * Corazones.PASOS <= nivel * alto + Corazones.PASOS / 2;
            int color = nivel < 0 ? ROTO : lleno ? LLENO : VACIO;
            renglon(salida, lugar, FORMA[y], x, y, color, 0);
            if (nivel <= -Corazones.PASOS / 4) {
                renglon(salida, lugar, GRIETA[y], x, y, RAJA, 0.05f);
            }
        }
        int queda = npc.presencia().quedaDeFlecha();
        if (queda > 0) {
            boolean sube = npc.presencia().flecha() > 0;
            int opaco = (int) (255 * Math.min(1, (queda - parcial) / SE_VA));
            int color = (sube ? SUBE : BAJA) & 0xFFFFFF | Math.max(0, opaco) << 24;
            // Da un brinquito hacia donde apunta.
            float brinco = (float) Math.sin((SE_VE - queda + parcial) * 0.35f) * 1.2f * (sube ? -1 : 1);
            for (int y = 0; y < FLECHA.length; y++) {
                renglon(salida, lugar, FLECHA[sube ? y : FLECHA.length - 1 - y], ancho / 2f + 4, y + 1.5f + brinco, color, 0);
            }
        }
        pose.popPose();
    }

    /** Junta los pixeles seguidos en un solo rectángulo. */
    private static void renglon(VertexConsumer salida, Matrix4f lugar, String renglon, float x, float y, int color, float z) {
        for (int desde = renglon.indexOf('X'); desde >= 0; ) {
            int hasta = desde;
            while (hasta < renglon.length() && renglon.charAt(hasta) == 'X') {
                hasta++;
            }
            caja(salida, lugar, x + desde, y, x + hasta, y + 1, z, color);
            desde = renglon.indexOf('X', hasta);
        }
    }

    private static void caja(VertexConsumer salida, Matrix4f lugar, float x1, float y1, float x2, float y2, float z, int color) {
        salida.addVertex(lugar, x1, y1, z).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        salida.addVertex(lugar, x1, y2, z).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        salida.addVertex(lugar, x2, y2, z).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        salida.addVertex(lugar, x2, y1, z).setColor(color).setLight(LightTexture.FULL_BRIGHT);
    }
}
