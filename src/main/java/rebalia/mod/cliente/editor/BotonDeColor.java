package rebalia.mod.cliente.editor;

import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphics;
import rebalia.mod.cliente.piezas.Boton;

/** Enseña un color y al tocarlo deja cambiarlo. */
final class BotonDeColor extends Boton {
    private final int color;

    /** @param alCancelar deja las cosas como estaban antes de abrirlo */
    BotonDeColor(String titulo, int color, List<Integer> sugeridos, IntConsumer alCambiar, Runnable alCancelar) {
        super(EscogerColor.escrito(color), () -> new EscogerColor(titulo, color, sugeridos, alCambiar, alCancelar).abrir());
        this.color = color;
    }

    @Override
    protected void renderWidget(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        super.renderWidget(dibujo, ratonX, ratonY, parcial);
        dibujo.fill(getX() + 3, getY() + 3, getX() + 14, getY() + height - 3, 0xff000000 | color);
    }
}
