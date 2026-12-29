// Origen: Blockphone, common/src/main/java/dev/blockphone/api/client/PhoneAppScreen.java
package rebalia.mod.cliente.celular;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import rebalia.mod.celular.RedDelCelular;

/**
 * La pantalla de una aplicación. El celular pone el marco, la hora, el título con su botón de regresar y el tamaño; aquí solo se dibuja
 * en {@code x, y, ancho, alto}. El ratón ya llega en esas mismas medidas.
 */
public abstract class PantallaDeApp {
    protected final Font letra = Trazos.letra();
    protected int x;
    protected int y;
    protected int ancho;
    protected int alto;
    protected VentanaDeCelular celular;
    private App app;
    final List<AbstractWidget> piezas = new ArrayList<>();

    /** La pone en su lugar. Se repite cada que cambia el tamaño de la ventana del juego. */
    final void poner(VentanaDeCelular celular, App app, int x, int y, int ancho, int alto) {
        boolean esNueva = this.celular == null;
        this.celular = celular;
        this.app = app;
        this.x = x;
        this.y = y;
        this.ancho = ancho;
        this.alto = alto;
        piezas.clear();
        armar();
        if (esNueva) {
            alAbrir();
        }
    }

    // ---- Lo que cada aplicación escribe ----

    /** Agrega sus campos de texto con {@link #agregar}. Los de antes ya se quitaron, así que lo escrito se guarda aparte. */
    protected void armar() {
    }

    /** Una sola vez, al abrirla. Aquí se le piden sus datos al servidor. */
    protected void alAbrir() {
    }

    /** Lo que llega del servidor mientras está abierta. */
    protected void recibir(CustomPacketPayload mensaje) {
    }

    /** Veinte veces por segundo. */
    protected void tick() {
    }

    /** El fondo ya está pintado. */
    protected abstract void dibujar(GuiGraphics dibujo, int ratonX, int ratonY, float parcial);

    /** Verdadero si el clic ya se usó. */
    protected boolean clic(double ratonX, double ratonY, int boton) {
        return false;
    }

    protected boolean arrastrar(double ratonX, double ratonY, double cuantoX, double cuantoY) {
        return false;
    }

    /** @param cuanto mayor que 0 si la rueda va hacia arriba */
    protected boolean rueda(double ratonX, double ratonY, double cuanto) {
        return false;
    }

    protected boolean tecla(int tecla) {
        return false;
    }

    /** El botón de regresar o Escape. Verdadero si ella misma regresó a otra parte suya; si no, se va al inicio. */
    protected boolean regresar() {
        return false;
    }

    protected int fondo() {
        return Trazos.fondo();
    }

    protected String titulo() {
        return app.nombre();
    }

    // ---- Ayudas ----

    protected final <T extends AbstractWidget> T agregar(T pieza) {
        piezas.add(pieza);
        return celular.conPieza(pieza);
    }

    /** Dibuja solo adentro de ese rectángulo, hasta {@link #soltarRecorte}. En vez de {@code enableScissor}, que no sabe del tamaño del celular. */
    protected final void recortar(GuiGraphics dibujo, int x1, int y1, int x2, int y2) {
        celular.recortar(dibujo, x1, y1, x2, y2);
    }

    protected final void soltarRecorte(GuiGraphics dibujo) {
        dibujo.disableScissor();
    }

    protected static void mandar(CustomPacketPayload mensaje) {
        PacketDistributor.sendToServer(mensaje);
    }

    protected static void pedir(RedDelCelular.Aplicacion cual) {
        mandar(new RedDelCelular.Pedir(cual.ordinal()));
    }
}
