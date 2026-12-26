package rebalia.mod.cliente.editor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;
import rebalia.mod.cliente.piezas.Campo;
import rebalia.mod.cliente.piezas.Estilo;

/** Una lista para escoger algo, con buscador. */
final class Escoger extends Emergente {
    /**
     * @param valor   lo que se escribe en el archivo
     * @param texto   lo que se lee en la lista
     * @param detalle más chico, a la derecha
     * @param icono   el objeto que se dibuja a su lado, o null
     */
    record Opcion(String valor, String texto, String detalle, ItemStack icono) {
        Opcion(String valor, String texto, String detalle) {
            this(valor, texto, detalle, null);
        }

        Opcion(String valor) {
            this(valor, valor, "", null);
        }

        private boolean tiene(String buscado) {
            return Buscar.coincide(buscado, texto, valor, detalle);
        }
    }

    private static final int ARRIBA = 38;
    private final List<Opcion> todas;
    private final String actual;
    private final boolean seVaLoEscrito;
    private final Consumer<String> alEscoger;
    private final int altoDeUna;
    private List<Opcion> vistas;
    private String buscado = "";
    private double desplazo;
    private int senalada = -1;

    /** @param seVaLoEscrito si también se puede usar algo que no está en la lista */
    Escoger(String titulo, List<Opcion> opciones, String actual, boolean seVaLoEscrito, Consumer<String> alEscoger) {
        super(titulo, 260, ARRIBA + 6 + Math.max(3, opciones.size()) * (opciones.stream().anyMatch(una -> una.icono != null) ? 18 : 12));
        this.todas = opciones;
        this.vistas = opciones;
        this.actual = actual;
        this.seVaLoEscrito = seVaLoEscrito;
        this.alEscoger = alEscoger;
        this.altoDeUna = opciones.stream().anyMatch(una -> una.icono != null) ? 18 : 12;
    }

    @Override
    void llenar() {
        var buscador = new Campo(buscado, seVaLoEscrito ? "Buscar o escribir otro" : "Buscar", this::buscar).ancho(ancho - 12);
        buscador.setPosition(x + 6, y + 18);
        addRenderableWidget(buscador);
        setInitialFocus(buscador);
        for (int i = 0; i < vistas.size(); i++) {
            if (vistas.get(i).valor.equals(actual)) {
                senalada = i;
                mostrar(i);
            }
        }
    }

    private void buscar(String texto) {
        buscado = texto;
        vistas = new ArrayList<>(todas.stream().filter(una -> una.tiene(texto)).toList());
        // Primero lo que se llama justo así: «leather» es el cuero, no el casco de cuero.
        vistas.sort(Comparator.comparing(una -> !Buscar.esIgual(texto, una.texto) && !Buscar.esIgual(texto, una.detalle)));
        String exacto = texto.strip();
        if (seVaLoEscrito && !exacto.isEmpty() && todas.stream().noneMatch(una -> una.valor.equals(exacto))) {
            vistas.add(new Opcion(exacto, "Usar «" + exacto + "»", ""));
        }
        desplazo = 0;
        senalada = vistas.isEmpty() || texto.isEmpty() ? -1 : 0;
    }

    private int altoDeLaLista() {
        return alto - ARRIBA - 4;
    }

    private void desplazar(double cuanto) {
        desplazo = Math.clamp(cuanto, 0, Math.max(0, vistas.size() * altoDeUna - altoDeLaLista()));
    }

    private void mostrar(int cual) {
        double suya = cual * altoDeUna;
        desplazar(Math.clamp(desplazo, suya + altoDeUna - altoDeLaLista(), suya));
    }

    private int en(double ratonX, double ratonY) {
        if (ratonX < x + 3 || ratonX > x + ancho - 3 || ratonY < y + ARRIBA || ratonY >= y + ARRIBA + altoDeLaLista()) {
            return -1;
        }
        int cual = (int) ((ratonY - y - ARRIBA + desplazo) / altoDeUna);
        return cual < vistas.size() ? cual : -1;
    }

    private void escoger(int cual) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
        Opcion elegida = vistas.get(cual);
        onClose();
        alEscoger.accept(elegida.valor);
    }

    @Override
    public boolean mouseClicked(double ratonX, double ratonY, int boton) {
        int cual = en(ratonX, ratonY);
        if (cual >= 0) {
            escoger(cual);
            return true;
        }
        return super.mouseClicked(ratonX, ratonY, boton);
    }

    @Override
    public boolean mouseScrolled(double ratonX, double ratonY, double deLado, double deAlto) {
        desplazar(desplazo - deAlto * altoDeUna * 3);
        return true;
    }

    @Override
    public boolean keyPressed(int tecla, int codigo, int modificadores) {
        if ((tecla == GLFW.GLFW_KEY_DOWN || tecla == GLFW.GLFW_KEY_UP) && !vistas.isEmpty()) {
            senalada = Math.clamp(senalada + (tecla == GLFW.GLFW_KEY_DOWN ? 1 : -1), 0, vistas.size() - 1);
            mostrar(senalada);
            return true;
        }
        if ((tecla == GLFW.GLFW_KEY_ENTER || tecla == GLFW.GLFW_KEY_KP_ENTER) && senalada >= 0 && senalada < vistas.size()) {
            escoger(senalada);
            return true;
        }
        return super.keyPressed(tecla, codigo, modificadores);
    }

    @Override
    public void render(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        super.render(dibujo, ratonX, ratonY, parcial);
        int arriba = y + ARRIBA;
        int bajoElRaton = en(ratonX, ratonY);
        dibujo.enableScissor(x + 1, arriba, x + ancho - 1, arriba + altoDeLaLista());
        int desde = (int) (desplazo / altoDeUna);
        for (int i = desde; i < vistas.size() && i <= desde + altoDeLaLista() / altoDeUna + 1; i++) {
            Opcion una = vistas.get(i);
            int suya = arriba + i * altoDeUna - (int) desplazo;
            if (i == bajoElRaton || i == senalada) {
                dibujo.fill(x + 3, suya, x + ancho - 3, suya + altoDeUna, i == bajoElRaton ? 0xff_4a3a28 : 0xff_3a2d21);
            }
            int izquierda = x + 7;
            if (altoDeUna == 18) {
                if (una.icono != null) {
                    dibujo.renderItem(una.icono, izquierda, suya + 1);
                }
                izquierda += 20;
            }
            int medio = suya + (altoDeUna - 8) / 2;
            int detalle = Math.min(font.width(una.detalle), ancho / 2);
            dibujo.drawString(font, Estilo.recortar(font, una.detalle, detalle), x + ancho - 7 - detalle, medio, Estilo.APAGADO, false);
            dibujo.drawString(font, Estilo.recortar(font, una.texto, x + ancho - 12 - detalle - izquierda), izquierda, medio,
                    una.valor.equals(actual) ? Estilo.DORADO : Estilo.TEXTO, false);
        }
        dibujo.disableScissor();
        if (vistas.isEmpty()) {
            dibujo.drawString(font, "No hay nada que se llame así", x + 7, arriba + 2, Estilo.TENUE, false);
        }
    }
}
