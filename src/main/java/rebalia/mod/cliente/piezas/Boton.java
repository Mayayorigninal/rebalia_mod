package rebalia.mod.cliente.piezas;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** Un botón. Sin ancho propio, ocupa el que sobre en su renglón. */
public class Boton extends AbstractButton {
    private final Runnable alTocar;
    private int color = Estilo.TEXTO;
    private boolean encendido;
    private boolean aLaIzquierda;

    public Boton(String texto, Runnable alTocar) {
        super(0, 0, 0, Estilo.ALTO, Component.literal(texto));
        this.alTocar = alTocar;
    }

    /** Tan ancho como su texto. */
    public static Boton justo(String texto, Runnable alTocar) {
        var boton = new Boton(texto, alTocar);
        boton.width = Math.max(Estilo.ALTO, letra().width(texto) + 10);
        return boton;
    }

    public static Font letra() {
        return Minecraft.getInstance().font;
    }

    public Boton ayuda(String texto) {
        setTooltip(Tooltip.create(Component.literal(texto)));
        return this;
    }

    public Boton color(int cual) {
        color = cual;
        return this;
    }

    /** Resaltado, como la pestaña que se está viendo. */
    public Boton encendido(boolean si) {
        encendido = si;
        return this;
    }

    public Boton aLaIzquierda() {
        aLaIzquierda = true;
        return this;
    }

    public Boton activo(boolean si) {
        active = si;
        return this;
    }

    @Override
    public void onPress() {
        alTocar.run();
    }

    @Override
    protected void renderWidget(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        boolean senalado = active && isHoveredOrFocused();
        Estilo.caja(dibujo, getX(), getY(), width, height, encendido ? 0xff_4a3a28 : senalado ? 0xff_3a2d21 : Estilo.FONDO_DE_CAJA,
                senalado || encendido ? Estilo.DORADO : Estilo.BORDE);
        var texto = Estilo.recortar(letra(), getMessage().getString(), width - 6);
        int x = aLaIzquierda ? getX() + 4 : getX() + (width - letra().width(texto)) / 2 + 1;
        dibujo.drawString(letra(), texto, x, getY() + (height - 8) / 2, active ? color : Estilo.APAGADO, false);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrador) {
        defaultButtonNarrationText(narrador);
    }
}
