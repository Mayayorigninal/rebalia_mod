package rebalia.mod.cliente;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import rebalia.mod.cliente.piezas.Estilo;

/** Botón pequeño de 14×14 en el cuadro de diálogo (lápiz para corregir frase o pergamino para historial). */
final class BotonDeLapiz {
    static final int LADO = 14;
    private final boolean esHistorial;
    private final Component ayuda;
    private int x;
    private int y;
    private boolean visible;

    BotonDeLapiz() {
        this(false, "Corregir esta frase");
    }

    static BotonDeLapiz historial() {
        return new BotonDeLapiz(true, "Historial de conversación");
    }

    private BotonDeLapiz(boolean esHistorial, String ayuda) {
        this.esHistorial = esHistorial;
        this.ayuda = Component.literal(ayuda);
    }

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
        if (esHistorial) {
            dibujarIconoHistorial(dibujo, x, y, senalado);
        } else {
            dibujarIconoLapiz(dibujo, x, y, senalado);
        }
        if (senalado) {
            dibujo.renderTooltip(letra, ayuda, ratonX, ratonY);
        }
    }

    static void dibujarIconoLapiz(GuiGraphics dibujo, int x, int y, boolean senalado) {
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
    }

    private static void dibujarIconoHistorial(GuiGraphics dibujo, int x, int y, boolean senalado) {
        Estilo.caja(dibujo, x, y, LADO, LADO, senalado ? 0xff_3a2d21 : Estilo.FONDO_DE_CAJA,
                senalado ? Estilo.DORADO : Estilo.BORDE);
        int trazo = senalado ? Estilo.DORADO : Estilo.TENUE;
        dibujo.fill(x + 3, y + 3, x + 11, y + 4, trazo);
        dibujo.fill(x + 3, y + 3, x + 4, y + 11, trazo);
        dibujo.fill(x + 10, y + 3, x + 11, y + 11, trazo);
        dibujo.fill(x + 3, y + 10, x + 11, y + 11, trazo);
        dibujo.fill(x + 5, y + 5, x + 9, y + 6, Estilo.TEXTO);
        dibujo.fill(x + 5, y + 7, x + 9, y + 8, Estilo.TEXTO);
        dibujo.fill(x + 5, y + 9, x + 8, y + 10, Estilo.APAGADO);
    }
}
