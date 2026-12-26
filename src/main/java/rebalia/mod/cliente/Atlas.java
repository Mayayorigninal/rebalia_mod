package rebalia.mod.cliente;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceMetadata;
import rebalia.mod.RebaliaMod;
import rebalia.mod.apariencia.Compositor;

/**
 * Una sola textura con una celda para cada NPC que se ve. Como todos comparten textura, la tarjeta de video
 * los dibuja a todos de una vez y no uno por uno.
 */
final class Atlas extends AbstractTexture {
    static final ResourceLocation LUGAR = ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, "npcs");
    static final RenderType TIPO = RenderType.entityCutoutNoCull(LUGAR);
    private static final int ANCHO = 2048;
    private static final int ALTO = 1024;
    /** Un píxel libre de cada lado, para que un vecino no se asome por el borde. */
    private static final int CELDA = Compositor.LADO + 2;
    private static final int COLUMNAS = ANCHO / CELDA;
    static final int CELDAS = COLUMNAS * (ALTO / CELDA);

    @Override
    public void load(ResourceManager recursos) {
        TextureUtil.prepareImage(getId(), ANCHO, ALTO);
    }

    private static int x(int celda) {
        return celda % COLUMNAS * CELDA + 1;
    }

    private static int y(int celda) {
        return celda / COLUMNAS * CELDA + 1;
    }

    /** Sube esos píxeles a una celda. */
    void subir(int celda, int[] pixeles) {
        try (NativeImage imagen = new NativeImage(CELDA, CELDA, true)) {
            for (int i = 0; i < pixeles.length; i++) {
                int color = pixeles[i];
                // NativeImage guarda los colores al revés: azul, verde y rojo.
                imagen.setPixelRGBA(i % Compositor.LADO + 1, i / Compositor.LADO + 1,
                        color & 0xFF00FF00 | (color & 0xFF) << 16 | color >> 16 & 0xFF);
            }
            bind();
            imagen.upload(0, x(celda) - 1, y(celda) - 1, false);
        }
    }

    /** La celda como la entiende Minecraft, que se encarga de mover las coordenadas del modelo a su lugar. */
    static TextureAtlasSprite recorte(int celda) {
        // Solo importa su tamaño: los píxeles viven en la tarjeta de video.
        var contenido = new SpriteContents(LUGAR.withSuffix("/" + celda), new FrameSize(Compositor.LADO, Compositor.LADO),
                new NativeImage(Compositor.LADO, Compositor.LADO, true), ResourceMetadata.EMPTY);
        return new Recorte(contenido, x(celda), y(celda));
    }

    private static final class Recorte extends TextureAtlasSprite {
        Recorte(SpriteContents contenido, int x, int y) {
            super(LUGAR, contenido, ANCHO, ALTO, x, y);
        }
    }
}
