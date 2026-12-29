package rebalia.mod.cliente.celular;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import java.awt.image.BufferedImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Una copia chica de lo que se ve, para mandarla en una videollamada. La encoge la tarjeta de video: bajar la imagen
 * completa cinco veces por segundo sí se nota en una computadora modesta.
 */
final class CuadroEnVivo {
    private static RenderTarget doble;
    private static RenderTarget chico;

    private CuadroEnVivo() {
    }

    /** Recorta el centro. Se llama con el mundo ya dibujado y antes que la ventana; quien la recibe la cierra. */
    static NativeImage tomar(int ancho, int alto) {
        if (chico == null || chico.width != ancho || chico.height != alto) {
            olvidar();
            doble = new TextureTarget(ancho * 2, alto * 2, false, Minecraft.ON_OSX);
            chico = new TextureTarget(ancho, alto, false, Minecraft.ON_OSX);
        }
        RenderTarget origen = Minecraft.getInstance().getMainRenderTarget();
        int corteAncho = Math.min(origen.width, Math.max(1, origen.height * ancho / alto));
        int corteAlto = Math.min(origen.height, Math.max(1, origen.width * alto / ancho));
        copiar(origen, (origen.width - corteAncho) / 2, (origen.height - corteAlto) / 2, corteAncho, corteAlto, doble);
        copiar(doble, 0, 0, doble.width, doble.height, chico);
        NativeImage toma = Screenshot.takeScreenshot(chico);
        origen.bindWrite(true);
        return toma;
    }

    private static void copiar(RenderTarget de, int x, int y, int ancho, int alto, RenderTarget a) {
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, de.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, a.frameBufferId);
        GlStateManager._glBlitFrameBuffer(x, y, x + ancho, y + alto, 0, 0, a.width, a.height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);
    }

    static BufferedImage aImagen(NativeImage toma) {
        var imagen = new BufferedImage(toma.getWidth(), toma.getHeight(), BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < toma.getHeight(); y++) {
            for (int x = 0; x < toma.getWidth(); x++) {
                int abgr = toma.getPixelRGBA(x, y);
                imagen.setRGB(x, y, (abgr & 0xFF) << 16 | abgr & 0xFF00 | abgr >> 16 & 0xFF);
            }
        }
        return imagen;
    }

    static void olvidar() {
        if (chico != null) {
            chico.destroyBuffers();
            doble.destroyBuffers();
            chico = null;
            doble = null;
        }
    }
}
