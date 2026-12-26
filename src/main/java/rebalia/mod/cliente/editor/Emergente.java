package rebalia.mod.cliente.editor;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import rebalia.mod.cliente.piezas.Estilo;

/** Una ventana chica encima de otra. Se cierra con Escape o con un clic afuera. */
abstract class Emergente extends Screen {
    /** Lo que se ve detrás, y a donde se vuelve. */
    final Screen debajo = Minecraft.getInstance().screen;
    private final int anchoPedido;
    private final int altoPedido;
    int x;
    int y;
    int ancho;
    int alto;

    Emergente(String titulo, int ancho, int alto) {
        super(Component.literal(titulo));
        anchoPedido = ancho;
        altoPedido = alto;
    }

    void abrir() {
        Minecraft.getInstance().pushGuiLayer(this);
    }

    @Override
    protected void init() {
        ancho = Math.min(anchoPedido, width - 10);
        alto = Math.min(altoPedido, height - 10);
        x = (width - ancho) / 2;
        y = (height - alto) / 2;
        llenar();
    }

    /** Pone lo suyo, debajo del título. */
    abstract void llenar();

    @Override
    public boolean mouseClicked(double ratonX, double ratonY, int boton) {
        if (ratonX < x || ratonX >= x + ancho || ratonY < y || ratonY >= y + alto) {
            onClose();
            return true;
        }
        return super.mouseClicked(ratonX, ratonY, boton);
    }

    @Override
    public void renderBackground(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        dibujo.fill(0, 0, width, height, 0x90_000000);
        Estilo.caja(dibujo, x, y, ancho, alto, Estilo.FONDO_DEL_PANEL, Estilo.DORADO);
        dibujo.drawString(font, title, x + 6, y + 6, Estilo.DORADO, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
