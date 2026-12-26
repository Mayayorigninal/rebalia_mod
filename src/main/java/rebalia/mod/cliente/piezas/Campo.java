package rebalia.mod.cliente.piezas;

import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** Un texto de un renglón. */
public final class Campo extends EditBox {
    private static final int LARGO = 2000;

    /** @param pista lo que se ve mientras está vacío */
    public Campo(String texto, String pista, Consumer<String> alCambiar) {
        super(Boton.letra(), 0, 0, 0, Estilo.ALTO, Component.literal(pista));
        setBordered(false);
        setMaxLength(LARGO);
        setTextColor(Estilo.TEXTO);
        setHint(Component.literal(pista).withColor(Estilo.APAGADO));
        setValue(texto);
        moveCursorToStart(false);
        setResponder(alCambiar);
    }

    public Campo ancho(int cual) {
        width = cual;
        return this;
    }

    public Campo ayuda(String texto) {
        setTooltip(Tooltip.create(Component.literal(texto)));
        return this;
    }

    @Override
    public int getInnerWidth() {
        return width - 8;
    }

    @Override
    public void renderWidget(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        Estilo.caja(dibujo, getX(), getY(), width, height, Estilo.FONDO_DE_CAMPO,
                isFocused() ? Estilo.DORADO : isHovered() ? Estilo.TENUE : Estilo.BORDE);
        // Sin su marco, Minecraft escribe desde la esquina.
        dibujo.pose().pushPose();
        dibujo.pose().translate(4, (height - 8) / 2f, 0);
        super.renderWidget(dibujo, ratonX, ratonY, parcial);
        dibujo.pose().popPose();
    }

    @Override
    public void onClick(double x, double y) {
        super.onClick(x - 4, y);
    }
}
