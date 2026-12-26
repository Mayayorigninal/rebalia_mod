package rebalia.mod.cliente.editor;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractContainerWidget;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.CommonComponents;
import org.lwjgl.glfw.GLFW;
import rebalia.mod.cliente.piezas.Estilo;

/**
 * Una columna de renglones que se desplaza con la rueda. En cada renglón, lo que trae su propio ancho lo conserva y lo
 * demás se reparte el espacio que queda.
 */
final class Panel extends AbstractContainerWidget {
    private static final int MARGEN = 5;
    private static final int BARRA = 6;
    private static final int SANGRIA = 5;

    /** @param cajas cuántas cajas abiertas lo contienen */
    private record Renglon(List<AbstractWidget> piezas, int cajas) {
        int alto() {
            return piezas.stream().mapToInt(AbstractWidget::getHeight).max().orElse(0);
        }
    }

    /** Un recuadro alrededor de varios renglones. Los números son del primero y del que sigue al último. */
    private record Caja(int desde, int hasta, int profundidad) {
    }

    private final List<Renglon> renglones = new ArrayList<>();
    private final List<AbstractWidget> piezas = new ArrayList<>();
    private final List<Caja> cajas = new ArrayList<>();
    private final List<Integer> abiertas = new ArrayList<>();
    private double desplazo;
    private int largo;
    private boolean jalandoLaBarra;

    Panel(int x, int y, int ancho, int alto) {
        super(x, y, ancho, alto, CommonComponents.EMPTY);
    }

    // ---- Llenar ----

    void vaciar() {
        renglones.clear();
        piezas.clear();
        cajas.clear();
        abiertas.clear();
        setFocused(null);
    }

    /** Lo ancho que puede ser un renglón ahora. */
    int libre() {
        return width - MARGEN * 2 - BARRA - abiertas.size() * SANGRIA * 2;
    }

    /** Lo que mide el nombre de un campo, a su izquierda. */
    int anchoDelNombre() {
        return Math.clamp(libre() * 3L / 10, 50, 90);
    }

    void agregar(AbstractWidget... suyas) {
        int conAncho = Stream.of(suyas).mapToInt(AbstractWidget::getWidth).sum();
        long sinAncho = Stream.of(suyas).filter(pieza -> pieza.getWidth() == 0).count();
        int cabe = libre() - (suyas.length - 1) * Estilo.ESPACIO;
        if (conAncho > cabe) {
            // En una pantalla chica se aprietan todas por igual.
            for (AbstractWidget pieza : suyas) {
                pieza.setWidth(pieza.getWidth() * cabe / conAncho);
            }
        }
        int queda = libre() - conAncho - (suyas.length - 1) * Estilo.ESPACIO;
        for (AbstractWidget pieza : suyas) {
            if (pieza.getWidth() == 0) {
                pieza.setWidth((int) (queda / sinAncho));
                queda -= pieza.getWidth();
                sinAncho--;
            }
            if (pieza instanceof Area area) {
                area.alCrecer(this::acomodar);
            }
        }
        renglones.add(new Renglon(List.of(suyas), abiertas.size()));
        piezas.addAll(List.of(suyas));
    }

    /** Un campo con su nombre a la izquierda. */
    void campo(String nombre, AbstractWidget... suyas) {
        agregar(Stream.concat(Stream.of(new Letrero(nombre, anchoDelNombre(), Estilo.TENUE)), Stream.of(suyas))
                .toArray(AbstractWidget[]::new));
    }

    void titulo(String texto) {
        agregar(new Letrero(texto, libre(), Estilo.DORADO));
    }

    void nota(String texto) {
        agregar(Letrero.largo(texto, libre(), Estilo.TENUE));
    }

    void abrirCaja() {
        abiertas.add(renglones.size());
    }

    void cerrarCaja() {
        int profundidad = abiertas.size() - 1;
        cajas.add(new Caja(abiertas.removeLast(), renglones.size(), profundidad));
    }

    // ---- Acomodar ----

    void acomodar() {
        int arriba = getY() + MARGEN - (int) desplazo;
        int y = arriba;
        for (int i = 0; i < renglones.size(); i++) {
            Renglon renglon = renglones.get(i);
            y += orillas(i);
            int x = getX() + MARGEN + renglon.cajas * SANGRIA;
            for (AbstractWidget pieza : renglon.piezas) {
                pieza.setPosition(x, y);
                pieza.visible = y + pieza.getHeight() > getY() && y < getY() + height;
                x += pieza.getWidth() + Estilo.ESPACIO;
            }
            y += renglon.alto() + Estilo.ESPACIO;
        }
        y += orillas(renglones.size());
        largo = y - arriba + MARGEN * 2;
        double tope = Math.max(0, largo - height);
        if (desplazo > tope) {
            desplazo = tope;
            acomodar();
        }
    }

    /** Lo que ocupan arriba de ese renglón las cajas que empiezan o acaban ahí. */
    private int orillas(int renglon) {
        return (int) cajas.stream().filter(caja -> caja.desde == renglon).count() * SANGRIA
                + (int) cajas.stream().filter(caja -> caja.hasta == renglon).count() * SANGRIA;
    }

    double desplazo() {
        return desplazo;
    }

    void desplazar(double cuanto) {
        desplazo = Math.clamp(cuanto, 0, Math.max(0, largo - height));
        acomodar();
    }

    /** Baja hasta el final, donde queda lo recién agregado. */
    void irAlFinal() {
        desplazar(Double.MAX_VALUE);
    }

    // ---- Dibujo ----

    @Override
    protected void renderWidget(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        dibujo.enableScissor(getX(), getY(), getX() + width, getY() + height);
        cajas.stream().sorted((a, b) -> a.profundidad - b.profundidad).forEach(caja -> dibujarCaja(dibujo, caja));
        boolean dentro = isMouseOver(ratonX, ratonY);
        for (AbstractWidget pieza : List.copyOf(piezas)) {
            pieza.render(dibujo, dentro ? ratonX : -1, dentro ? ratonY : -1, parcial);
        }
        dibujo.disableScissor();
        if (largo > height) {
            int alto = altoDeLaBarra();
            int y = getY() + (int) (desplazo * (height - alto) / (largo - height));
            dibujo.fill(getX() + width - BARRA + 1, y, getX() + width - 1, y + alto, jalandoLaBarra ? Estilo.DORADO : Estilo.BORDE);
        }
    }

    private void dibujarCaja(GuiGraphics dibujo, Caja caja) {
        if (caja.desde == caja.hasta) {
            return;
        }
        int x = getX() + MARGEN + caja.profundidad * SANGRIA;
        int y = renglones.get(caja.desde).piezas.getFirst().getY() - SANGRIA;
        Renglon ultimo = renglones.get(caja.hasta - 1);
        int abajo = ultimo.piezas.getFirst().getY() + ultimo.alto() + SANGRIA;
        int ancho = width - MARGEN * 2 - BARRA - caja.profundidad * SANGRIA * 2;
        Estilo.caja(dibujo, x, y, ancho, abajo - y, caja.profundidad % 2 == 0 ? 0xff_291f17 : 0xff_32261c, 0xff_43352a);
    }

    private int altoDeLaBarra() {
        return Math.max(16, height * height / largo);
    }

    // ---- Ratón y teclado ----

    @Override
    public List<? extends GuiEventListener> children() {
        // Una copia: un clic puede cambiar lo que hay.
        return List.copyOf(piezas);
    }

    @Override
    public boolean mouseClicked(double x, double y, int boton) {
        if (!isMouseOver(x, y)) {
            return false;
        }
        if (largo > height && x >= getX() + width - BARRA && boton == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            jalandoLaBarra = true;
            return true;
        }
        if (!super.mouseClicked(x, y, boton)) {
            setFocused(null);
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double x, double y, int boton, double deLado, double deAlto) {
        if (jalandoLaBarra) {
            desplazar(desplazo + deAlto * (largo - height) / Math.max(1, height - altoDeLaBarra()));
            return true;
        }
        return super.mouseDragged(x, y, boton, deLado, deAlto);
    }

    @Override
    public boolean mouseReleased(double x, double y, int boton) {
        jalandoLaBarra = false;
        return super.mouseReleased(x, y, boton);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double deLado, double deAlto) {
        if (getChildAt(x, y).orElse(null) instanceof Area area && area.esArchivo()) {
            return area.mouseScrolled(x, y, deLado, deAlto * 4);
        }
        desplazar(desplazo - deAlto * 24);
        return true;
    }

    @Override
    public void setFocused(GuiEventListener cual) {
        super.setFocused(cual);
        // Con la tecla Tab se puede llegar a algo que no se ve.
        if (cual instanceof AbstractWidget pieza && piezas.contains(pieza)) {
            if (pieza.getY() < getY()) {
                desplazar(desplazo - (getY() - pieza.getY()) - MARGEN);
            } else if (pieza.getHeight() < height && pieza.getY() + pieza.getHeight() > getY() + height) {
                desplazar(desplazo + pieza.getY() + pieza.getHeight() - getY() - height + MARGEN);
            }
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrador) {
        if (getFocused() instanceof AbstractWidget pieza) {
            pieza.updateNarration(narrador);
        }
    }
}
