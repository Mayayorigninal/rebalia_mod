package rebalia.mod.cliente.editor;

import java.util.Locale;
import java.util.function.DoubleConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Estilo;

/** Un número que se elige deslizando. */
final class Deslizador extends AbstractSliderButton {
    private final double minimo;
    private final double maximo;
    private final double paso;
    private final DoubleConsumer alCambiar;

    Deslizador(double valor, double minimo, double maximo, double paso, DoubleConsumer alCambiar) {
        super(0, 0, 0, Estilo.ALTO, CommonComponents.EMPTY, Math.clamp((valor - minimo) / (maximo - minimo), 0, 1));
        this.minimo = minimo;
        this.maximo = maximo;
        this.paso = paso;
        this.alCambiar = alCambiar;
        updateMessage();
    }

    private double elegido() {
        return Math.round((minimo + value * (maximo - minimo)) / paso) * paso;
    }

    /** Como se escribe en el archivo, sin ceros de más. */
    static String escrito(double numero) {
        String texto = String.format(Locale.ROOT, "%.3f", numero);
        return texto.replaceAll("\\.?0+$", "");
    }

    @Override
    protected void updateMessage() {
        setMessage(Component.literal(escrito(elegido())));
    }

    @Override
    protected void applyValue() {
        alCambiar.accept(elegido());
    }

    @Override
    public void renderWidget(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        Estilo.caja(dibujo, getX(), getY(), width, height, Estilo.FONDO_DE_CAMPO, isHoveredOrFocused() ? Estilo.TENUE : Estilo.BORDE);
        int x = getX() + 1 + (int) (value * (width - 8));
        dibujo.fill(getX() + 1, getY() + 1, x, getY() + height - 1, 0xff_3a2d21);
        dibujo.fill(x, getY() + 1, x + 6, getY() + height - 1, isHoveredOrFocused() ? Estilo.DORADO : 0xff_a5783c);
        String texto = getMessage().getString();
        dibujo.drawString(Boton.letra(), texto, getX() + (width - Boton.letra().width(texto)) / 2, getY() + 4, Estilo.TEXTO, true);
    }
}
