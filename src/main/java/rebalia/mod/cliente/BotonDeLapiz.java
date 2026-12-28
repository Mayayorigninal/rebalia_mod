package rebalia.mod.cliente;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import rebalia.mod.cliente.piezas.Estilo;

/** Botón pequeño con un lápiz en el cuadro de diálogo para abrir {@link VentanaDeFrases}. */
final class BotonDeLapiz {
    static final int LADO = 14;
    private int x;
    private int y;
    private boolean visible;

    void colocar(boolean visible, int x, int y) {
        this.visible = visible;
        this.x = x;
        this.y = y;
    }

    boolean en(double ratonX, double ratonY) {
        return visible && ratonX >= x && ratonX < x + LADO && ratonY >= y && ratonY < y + LADO;
    }

    boolean mouseClicked(double ratonX, double ratonY, Runnable alTocar) {
        if (!en(ratonX, ratonY)) {
            return false;
        }
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
        alTocar.run();
        return true;
    }

    void dibujar(GuiGraphics dibujo, Font letra, int ratonX, int ratonY) {
        if (!visible) {
            return;
        }
        boolean senalado = en(ratonX, ratonY);
        Estilo.caja(dibujo, x, y, LADO, LADO, senalado ? 0xff_3a2d21 : Estilo.FONDO_DE_CAJA,
                senalado ? Estilo.DORADO : Estilo.BORDE);
        int trazo = senalado ? Estilo.DORADO : Estilo.TENUE;
        dibujo.fill(x + 8, y + 3, x + 11, y + 5, Estilo.ERROR);
        dibujo.fill(x + 7, y + 4, x + 10, y + 6, trazo);
        dibujo.fill(x + 6, y + 5, x + 9, y + 7, trazo);
        dibujo.fill(x + 5, y + 6, x + 8, y + 8, trazo);
        dibujo.fill(x + 4, y + 7, x + 7, y + 9, trazo);
        dibujo.fill(x + 3, y + 9, x + 6, y + 11, Estilo.TEXTO);
        dibujo.fill(x + 3, y + 10, x + 4, y + 11, Estilo.BORDE);
        if (senalado) {
            dibujo.renderTooltip(letra, Component.literal("Corregir esta frase"), ratonX, ratonY);
        }
    }
}
