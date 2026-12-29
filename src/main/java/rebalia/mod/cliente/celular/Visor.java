package rebalia.mod.cliente.celular;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import rebalia.mod.Registros;
import rebalia.mod.celular.RedDelCelular;

/**
 * La cámara: el celular se quita de en medio, se apunta con la mira y el clic derecho toma la foto. Lo que se ve en la foto lo entiende
 * el servidor y contesta un {@link RedDelCelular.Visto}, que abre la aplicación «camara».
 */
public final class Visor {
    private static final int LARGO = 14;
    private static boolean apuntando;

    private Visor() {
    }

    /** Cierra el celular y se queda apuntando. */
    static void apuntar() {
        apuntando = true;
        Minecraft.getInstance().setScreen(null);
    }

    static void dejar() {
        apuntando = false;
    }

    private static boolean activo() {
        Minecraft juego = Minecraft.getInstance();
        if (apuntando && (juego.player == null || !juego.player.isHolding(Registros.CELULAR.get()))) {
            apuntando = false;
        }
        return apuntando && juego.screen == null;
    }

    /** Clic derecho toma la foto y clic izquierdo regresa al celular. Ninguno toca el mundo. */
    public static void alHacerClic(InputEvent.InteractionKeyMappingTriggered evento) {
        if (!activo()) {
            return;
        }
        evento.setCanceled(true);
        evento.setSwingHand(false);
        if (evento.isUseItem()) {
            PacketDistributor.sendToServer(new RedDelCelular.Foto());
            Minecraft.getInstance().player.playSound(net.minecraft.sounds.SoundEvents.SPYGLASS_USE, 1, 1.4f);
        } else if (evento.isAttack()) {
            apuntando = false;
            Aplicaciones.mostrar();
        }
    }

    public static void dibujar(GuiGraphics dibujo, DeltaTracker tiempo) {
        if (!activo()) {
            return;
        }
        int centroX = dibujo.guiWidth() / 2;
        int centroY = dibujo.guiHeight() / 2;
        int lado = Math.min(centroX, centroY) / 2;
        for (int a = -1; a <= 1; a += 2) {
            for (int b = -1; b <= 1; b += 2) {
                int x = centroX + a * lado;
                int y = centroY + b * lado;
                dibujo.fill(Math.min(x, x - a * LARGO), y, Math.max(x, x - a * LARGO), y + 1, Trazos.BLANCO);
                dibujo.fill(x, Math.min(y, y - b * LARGO), x + 1, Math.max(y, y - b * LARGO), Trazos.BLANCO);
            }
        }
        dibujo.drawCenteredString(Trazos.letra(), "Clic derecho: foto    Clic izquierdo: regresar", centroX, centroY + lado + 8, Trazos.BLANCO);
    }
}
