package rebalia.mod.cliente.celular;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.client.event.InputEvent;
import rebalia.mod.Registros;

/**
 * Visor de cámara frontal/trasera: usa la imagen que el juego ya dibuja (sin renderizar el mundo dos veces),
 * oculta el HUD solo durante 1 cuadro al tomar la foto y guarda en {@link FotosLocales}.
 */
public final class VisorDeFoto {
    private static final int LARGO = 16;

    private static boolean activo;
    private static boolean frontal;
    private static boolean capturar;
    private static CameraType camaraAnterior;
    private static boolean hudAnterior;
    private static int flashTicks;
    private static int avisoTicks;

    private VisorDeFoto() {
    }

    static boolean activo() {
        return activo;
    }

    static void abrir(boolean usarFrontal) {
        Minecraft juego = Minecraft.getInstance();
        if (!activo) {
            camaraAnterior = juego.options.getCameraType();
            hudAnterior = juego.options.hideGui;
        }
        activo = true;
        frontal = usarFrontal;
        capturar = false;
        flashTicks = 0;
        avisoTicks = 0;
        juego.options.setCameraType(frontal ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON);
        juego.setScreen(null);
    }

    public static void dejar() {
        if (!activo && !capturar) {
            return;
        }
        Minecraft juego = Minecraft.getInstance();
        if (camaraAnterior != null) {
            juego.options.setCameraType(camaraAnterior);
            camaraAnterior = null;
        }
        juego.options.hideGui = hudAnterior;
        activo = false;
        capturar = false;
        flashTicks = 0;
        avisoTicks = 0;
    }

    private static boolean sigueVivo() {
        Minecraft juego = Minecraft.getInstance();
        if (activo && (juego.player == null || !juego.player.isHolding(Registros.CELULAR.get()))) {
            dejar();
        }
        return activo && juego.screen == null;
    }

    public static void tick() {
        if (flashTicks > 0) {
            flashTicks--;
        }
        if (avisoTicks > 0) {
            avisoTicks--;
        }
        if (activo) {
            sigueVivo();
        }
    }

    /** Clic derecho: foto · Agacharse + clic derecho: girar cámara · Clic izquierdo: volver al celular. */
    public static void alHacerClic(InputEvent.InteractionKeyMappingTriggered evento) {
        if (!sigueVivo()) {
            return;
        }
        evento.setCanceled(true);
        evento.setSwingHand(false);
        Minecraft juego = Minecraft.getInstance();
        if (evento.isUseItem()) {
            if (juego.player != null && juego.player.isShiftKeyDown()) {
                frontal = !frontal;
                juego.options.setCameraType(frontal ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON);
                return;
            }
            if (!capturar) {
                capturar = true;
                hudAnterior = juego.options.hideGui;
                juego.options.hideGui = true;
                if (juego.player != null) {
                    juego.player.playSound(SoundEvents.SPYGLASS_USE, 0.9f, 1.3f);
                }
            }
        } else if (evento.isAttack()) {
            dejar();
            App fotos = Aplicaciones.una("fotos");
            VentanaDeCelular celular = Aplicaciones.mostrar();
            if (fotos != null) {
                celular.abrir(fotos);
            }
        }
    }

    /** Se ejecuta al terminar el cuadro: captura el framebuffer limpio y restaura el HUD de inmediato. */
    public static void alTerminarCuadro() {
        if (!capturar) {
            return;
        }
        Minecraft juego = Minecraft.getInstance();
        capturar = false;
        try {
            NativeImage toma = Screenshot.takeScreenshot(juego.getMainRenderTarget());
            flashTicks = 4;
            FotosLocales.guardar(toma, () -> avisoTicks = 35);
        } finally {
            juego.options.hideGui = hudAnterior;
        }
    }

    public static void dibujar(GuiGraphics dibujo, DeltaTracker tiempo) {
        if (!sigueVivo() || capturar) {
            return;
        }
        int w = dibujo.guiWidth();
        int h = dibujo.guiHeight();
        if (flashTicks > 0) {
            int alpha = Math.min(200, flashTicks * 50);
            dibujo.fill(0, 0, w, h, (alpha << 24) | 0x00FFFFFF);
        }
        int cx = w / 2;
        int cy = h / 2;
        int lado = Math.min(cx, cy) - 18;
        for (int a = -1; a <= 1; a += 2) {
            for (int b = -1; b <= 1; b += 2) {
                int px = cx + a * lado;
                int py = cy + b * lado;
                dibujo.fill(Math.min(px, px - a * LARGO), py, Math.max(px, px - a * LARGO), py + 2, Trazos.BLANCO);
                dibujo.fill(px, Math.min(py, py - b * LARGO), px + 2, Math.max(py, py - b * LARGO), Trazos.BLANCO);
            }
        }
        dibujo.drawCenteredString(Trazos.letra(), frontal ? "Cámara frontal" : "Cámara trasera", cx, 12, Trazos.BLANCO);
        if (avisoTicks > 0) {
            dibujo.drawCenteredString(Trazos.letra(), "Foto guardada en la galería", cx, 26, Trazos.VERDE);
        }
        dibujo.drawCenteredString(Trazos.letra(), "Clic der: foto · Agacharse+der: girar · Clic izq: volver", cx, h - 18, Trazos.BLANCO);
    }
}
