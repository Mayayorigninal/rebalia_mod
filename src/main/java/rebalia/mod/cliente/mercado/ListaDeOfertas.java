package rebalia.mod.cliente.mercado;

import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.mercado.RedDelMercado.Oferta;

/** Lo que se vende o se compra, un renglón por cosa. Se escoge con un clic o con las flechas, y corre con la rueda. */
final class ListaDeOfertas extends AbstractWidget {
    private static final int ALTO = 22;
    private static final int BLOQUEADO = 0xff_b5705a;

    private final VentanaDelMercado ventana;
    private final Runnable alEscoger;
    private List<Oferta> ofertas = List.of();
    private String escogida = "";
    private double corrido;

    ListaDeOfertas(VentanaDelMercado ventana, Runnable alEscoger) {
        super(0, 0, 0, 0, Component.literal("Lista de la tienda"));
        this.ventana = ventana;
        this.alEscoger = alEscoger;
    }

    void llenar(List<Oferta> nuevas) {
        ofertas = nuevas;
        if (escogida() == null) {
            escogida = nuevas.stream().filter(una -> una.motivo().isEmpty()).findFirst().map(Oferta::clave).orElse("");
        }
        correr(0);
    }

    /** La que está escogida, o null si no hay ninguna. */
    Oferta escogida() {
        return ofertas.stream().filter(una -> una.clave().equals(escogida)).findFirst().orElse(null);
    }

    private void escoger(int cual) {
        if (cual >= 0 && cual < ofertas.size() && ofertas.get(cual).motivo().isEmpty()) {
            escogida = ofertas.get(cual).clave();
            alEscoger.run();
        }
    }

    private int sobra() {
        return Math.max(0, ofertas.size() * ALTO - height);
    }

    private void correr(double cuanto) {
        corrido = Math.clamp(corrido + cuanto, 0, sobra());
    }

    private int cualEsta(double x, double y) {
        int cual = (int) Math.floor((y - getY() + corrido) / ALTO);
        return isMouseOver(x, y) && cual < ofertas.size() ? cual : -1;
    }

    // ---- Ratón y teclado ----

    @Override
    public void onClick(double x, double y) {
        escoger(cualEsta(x, y));
    }

    @Override
    public boolean mouseScrolled(double x, double y, double deLado, double deAlto) {
        correr(-deAlto * ALTO);
        return true;
    }

    @Override
    public boolean keyPressed(int tecla, int codigo, int modificadores) {
        int paso = tecla == GLFW.GLFW_KEY_DOWN ? 1 : tecla == GLFW.GLFW_KEY_UP ? -1 : 0;
        if (paso == 0 || ofertas.isEmpty()) {
            return false;
        }
        int cual = ofertas.indexOf(escogida()) + paso;
        while (cual >= 0 && cual < ofertas.size() && ofertas.get(cual).motivo().isPresent()) {
            cual += paso;
        }
        escoger(cual);
        int y = Math.clamp(cual, 0, ofertas.size() - 1) * ALTO;
        correr(y < corrido ? y - corrido : Math.max(0, y + ALTO - height - corrido));
        return true;
    }

    // ---- Dibujo ----

    @Override
    protected void renderWidget(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        Font letra = Boton.letra();
        Estilo.caja(dibujo, getX() - 1, getY() - 1, width + 2, height + 2, Estilo.FONDO_DE_CAMPO, isFocused() ? Estilo.DORADO : Estilo.BORDE);
        if (ofertas.isEmpty()) {
            dibujo.drawCenteredString(letra, "Ahora no hay nada", getX() + width / 2, getY() + height / 2 - 4, Estilo.TENUE);
            return;
        }
        int libre = width - (sobra() > 0 ? 5 : 0);
        int senalada = cualEsta(ratonX, ratonY);
        dibujo.enableScissor(getX(), getY(), getX() + width, getY() + height);
        for (int i = 0; i < ofertas.size(); i++) {
            int y = getY() + i * ALTO - (int) corrido;
            if (y + ALTO > getY() && y < getY() + height) {
                renglon(dibujo, letra, ofertas.get(i), y, libre, i == senalada);
            }
        }
        dibujo.disableScissor();
        if (sobra() > 0) {
            int barra = Math.max(12, height * height / (ofertas.size() * ALTO));
            int y = getY() + (int) ((height - barra) * corrido / sobra());
            dibujo.fill(getX() + width - 3, y, getX() + width - 1, y + barra, Estilo.BORDE);
        }
        if (senalada >= 0 && ratonX < getX() + 21) {
            dibujo.renderTooltip(letra, ofertas.get(senalada).objeto(), ratonX, ratonY);
        }
    }

    private void renglon(GuiGraphics dibujo, Font letra, Oferta oferta, int y, int libre, boolean senalado) {
        boolean seOfrece = oferta.motivo().isEmpty();
        boolean esEsta = oferta.clave().equals(escogida);
        if (esEsta) {
            Estilo.caja(dibujo, getX(), y, libre, ALTO, 0xff_4a3a28, Estilo.DORADO);
        } else if (senalado && seOfrece) {
            dibujo.fill(getX(), y, getX() + libre, y + ALTO, 0xff_2c2119);
        }
        dibujo.renderFakeItem(oferta.objeto(), getX() + 3, y + 3);
        int precio = ventana.dinero(dibujo, oferta.precio(), getX() + libre - 3, y + 7, seOfrece ? Estilo.DORADO : Estilo.APAGADO);
        String abajo = seOfrece ? cuantos(oferta) : oferta.motivo().get().getString();
        int arriba = abajo.isEmpty() ? y + 7 : y + 3;
        int cabe = precio - getX() - 28;
        String nombre = oferta.objeto().getHoverName().getString() + (oferta.cantidad() > 1 ? " ×" + oferta.cantidad() : "");
        dibujo.drawString(letra, Estilo.recortar(letra, nombre, cabe), getX() + 23, arriba,
                seOfrece && oferta.puede() > 0 ? Estilo.TEXTO : Estilo.TENUE, false);
        if (!abajo.isEmpty()) {
            dibujo.drawString(letra, Estilo.recortar(letra, abajo, cabe), getX() + 23, y + 12, seOfrece ? Estilo.TENUE : BLOQUEADO, false);
        }
    }

    /** Lo que conviene saber además del precio. */
    private static String cuantos(Oferta oferta) {
        if (oferta.quedan() == 0) {
            return oferta.seVende() ? "Se acabó por ahora" : "Ya no compra más por ahora";
        }
        if (oferta.quedan() > 0) {
            return !oferta.seVende() ? "Compra " + oferta.quedan() + " más" : (oferta.quedan() == 1 ? "Queda " : "Quedan ") + oferta.quedan();
        }
        return "";
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrador) {
        Oferta oferta = escogida();
        if (oferta != null) {
            narrador.add(NarratedElementType.TITLE, Component.literal(oferta.objeto().getHoverName().getString() + ", " + oferta.precio()));
        }
    }
}
