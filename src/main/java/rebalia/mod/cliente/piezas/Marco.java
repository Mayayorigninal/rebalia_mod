package rebalia.mod.cliente.piezas;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import rebalia.mod.RebaliaMod;

/**
 * Los marcos de las ventanas, que se estiran sin deformar las orillas. Minecraft sabe hacerlo ({@code blitSprite}), pero
 * repite el centro en cuadritos y le manda cada uno por separado a la tarjeta de video: un panel eran 700 envíos por
 * cuadro. Aquí el centro se estira y todo va en un solo envío. No uses {@code blitSprite} para algo que cambia de tamaño.
 */
public final class Marco {
    /** Lo que mide el dibujo y su orilla, igual que en herramientas/dibujar_ventana.py. */
    private static final int LADO = 16;
    private static final int ORILLA = 5;
    public static final Marco PANEL = new Marco("panel");

    private final ResourceLocation nombre;

    public Marco(String nombre) {
        this.nombre = ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, "dialogo/" + nombre);
    }

    public void dibujar(GuiGraphics dibujo, int x, int y, int ancho, int alto) {
        // Lo que esté pendiente va debajo.
        dibujo.flush();
        TextureAtlasSprite recorte = Minecraft.getInstance().getGuiSprites().getSprite(nombre);
        int[] equis = cortes(x, ancho);
        int[] yes = cortes(y, alto);
        float[] u = new float[4];
        float[] v = new float[4];
        int[] delDibujo = cortes(0, LADO);
        for (int i = 0; i < 4; i++) {
            u[i] = recorte.getU((float) delDibujo[i] / LADO);
            v[i] = recorte.getV((float) delDibujo[i] / LADO);
        }
        RenderSystem.setShaderTexture(0, recorte.atlasLocation());
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        Matrix4f lugar = dibujo.pose().last().pose();
        BufferBuilder salida = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                salida.addVertex(lugar, equis[i], yes[j], 0).setUv(u[i], v[j]);
                salida.addVertex(lugar, equis[i], yes[j + 1], 0).setUv(u[i], v[j + 1]);
                salida.addVertex(lugar, equis[i + 1], yes[j + 1], 0).setUv(u[i + 1], v[j + 1]);
                salida.addVertex(lugar, equis[i + 1], yes[j], 0).setUv(u[i + 1], v[j]);
            }
        }
        BufferUploader.drawWithShader(salida.buildOrThrow());
        RenderSystem.disableBlend();
    }

    private static int[] cortes(int desde, int largo) {
        int orilla = Math.min(ORILLA, largo / 2);
        return new int[] {desde, desde + orilla, desde + largo - orilla, desde + largo};
    }
}
