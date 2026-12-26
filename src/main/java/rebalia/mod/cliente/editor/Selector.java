package rebalia.mod.cliente.editor;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Estilo;

/** Un botón que enseña lo elegido y abre una lista para cambiarlo. */
final class Selector extends Boton {
    private static final String FLECHA = "▾";

    private Selector(String texto, Runnable alTocar) {
        super(texto, alTocar);
        aLaIzquierda();
    }

    /** Las opciones se piden al abrir: algunas listas son largas. */
    static Selector de(String titulo, String actual, String siNada, Supplier<List<Escoger.Opcion>> opciones, boolean seVaLoEscrito,
                       Consumer<String> alEscoger) {
        return new Selector(actual.isEmpty() ? siNada : actual,
                () -> new Escoger(titulo, opciones.get(), actual, seVaLoEscrito, alEscoger).abrir());
    }

    /** Uno con pocas opciones fijas, cada una con el texto que se lee. */
    static Selector entre(String titulo, String actual, List<Escoger.Opcion> opciones, Consumer<String> alEscoger) {
        String texto = opciones.stream().filter(una -> una.valor().equals(actual)).map(Escoger.Opcion::texto).findFirst().orElse(actual);
        return new Selector(texto, () -> new Escoger(titulo, opciones, actual, false, alEscoger).abrir());
    }

    Selector ancho(int cual) {
        width = cual;
        return this;
    }

    @Override
    protected void renderWidget(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        super.renderWidget(dibujo, ratonX, ratonY, parcial);
        dibujo.fill(getX() + width - 11, getY() + 1, getX() + width - 1, getY() + height - 1, Estilo.FONDO_DE_CAJA);
        dibujo.drawString(Boton.letra(), FLECHA, getX() + width - 9, getY() + (height - 8) / 2, Estilo.TENUE, false);
    }
}
