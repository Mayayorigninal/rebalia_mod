package rebalia.mod.cliente.editor;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import rebalia.mod.cliente.piezas.Estilo;

/** Lo que comparten la lista de NPCs y la ventana para editar uno: el fondo, las noticias y a dónde se vuelve. */
abstract class PantallaDelEditor extends Screen {
    private static final long DURA = 6000;
    /** La que se ve al cerrar esta, o null para volver al juego. */
    final PantallaDelEditor anterior;
    private String noticia = "";
    private boolean esMala;
    private long desde;

    PantallaDelEditor(String titulo, PantallaDelEditor anterior) {
        super(Component.literal(titulo));
        this.anterior = anterior;
    }

    /** Llegó del servidor otra lista de lo que hay. */
    abstract void alCambiarElIndice();

    void avisar(String texto, boolean malo) {
        noticia = texto;
        esMala = malo;
        desde = Util.getMillis();
    }

    /** Lo último que se avisó, o "" si ya pasó un rato. */
    String noticia() {
        return Util.getMillis() - desde < DURA ? noticia : "";
    }

    int colorDeLaNoticia() {
        return esMala ? Estilo.ERROR : Estilo.BIEN;
    }

    void volver() {
        minecraft.setScreen(anterior);
    }

    @Override
    public void onClose() {
        volver();
    }

    @Override
    public void renderBackground(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        dibujo.fill(0, 0, width, height, Estilo.FONDO);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
