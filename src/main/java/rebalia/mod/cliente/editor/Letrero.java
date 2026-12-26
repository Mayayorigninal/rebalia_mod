package rebalia.mod.cliente.editor;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Estilo;

/** Texto que no se toca: títulos, nombres de campos y explicaciones. */
final class Letrero extends AbstractWidget {
    /** Null si es de un renglón, que se recorta al ancho que le toque. */
    private final List<FormattedCharSequence> renglones;
    private final int color;

    /** Uno de un renglón, centrado a lo alto de un campo. Con ancho 0, ocupa el que sobre. */
    Letrero(String texto, int ancho, int color) {
        super(0, 0, ancho, Estilo.ALTO, Component.literal(texto));
        this.renglones = null;
        this.color = color;
        active = false;
    }

    private Letrero(List<FormattedCharSequence> renglones, String texto, int ancho, int color) {
        super(0, 0, ancho, renglones.size() * 9 + 1, Component.literal(texto));
        this.renglones = renglones;
        this.color = color;
        active = false;
    }

    /** Uno que sigue en el renglón de abajo si no cabe. */
    static Letrero largo(String texto, int ancho, int color) {
        return new Letrero(Boton.letra().split(Component.literal(texto), ancho), texto, ancho, color);
    }

    @Override
    protected void renderWidget(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        if (renglones == null) {
            dibujo.drawString(Boton.letra(), Estilo.recortar(Boton.letra(), getMessage().getString(), width), getX(),
                    getY() + (height - 8) / 2, color, false);
            return;
        }
        int y = getY();
        for (FormattedCharSequence renglon : renglones) {
            dibujo.drawString(Boton.letra(), renglon, getX(), y, color, false);
            y += 9;
        }
    }

    @Override
    public boolean mouseClicked(double x, double y, int boton) {
        return false;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrador) {
        narrador.add(NarratedElementType.TITLE, getMessage());
    }
}
