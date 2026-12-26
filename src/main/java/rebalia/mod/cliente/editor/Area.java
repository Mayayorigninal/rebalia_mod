package rebalia.mod.cliente.editor;

import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Estilo;

/** Un texto largo. Crece con lo que lleva, salvo si es el archivo entero. */
final class Area extends MultiLineEditBox {
    private static final int LARGO_MAXIMO = 200_000;
    private final boolean esArchivo;
    private Runnable alCrecer = () -> { };

    private Area(int ancho, int alto, String texto, String pista, boolean esArchivo, Consumer<String> alCambiar) {
        super(Boton.letra(), 0, 0, ancho, alto, Component.literal(pista), Component.literal(pista));
        this.esArchivo = esArchivo;
        setCharacterLimit(LARGO_MAXIMO);
        setValue(texto);
        setScrollAmount(0);
        medir();
        setValueListener(nuevo -> {
            medir();
            alCambiar.accept(esArchivo ? nuevo : nuevo.replace('\n', ' '));
        });
    }

    /** Lo que alguien dice: sigue abajo si no cabe, pero es un solo renglón del archivo. */
    static Area frase(int ancho, String texto, String pista, Consumer<String> alCambiar) {
        return new Area(ancho, Estilo.ALTO, texto, pista, false, alCambiar);
    }

    static Area archivo(int ancho, int alto, String texto, Consumer<String> alCambiar) {
        // La barra para bajar va fuera de su ancho.
        return new Area(ancho - 8, alto, texto, "", true, alCambiar);
    }

    void alCrecer(Runnable hacer) {
        alCrecer = hacer;
    }

    boolean esArchivo() {
        return esArchivo;
    }

    private void medir() {
        int justo = getInnerHeight() + 8;
        if (!esArchivo && justo != height) {
            height = justo;
            alCrecer.run();
        }
    }

    @Override
    public boolean keyPressed(int tecla, int codigo, int modificadores) {
        if (!esArchivo && (tecla == GLFW.GLFW_KEY_ENTER || tecla == GLFW.GLFW_KEY_KP_ENTER)) {
            return true;
        }
        if (esArchivo && tecla == GLFW.GLFW_KEY_TAB) {
            // Los archivos YAML se acomodan con espacios.
            charTyped(' ', 0);
            charTyped(' ', 0);
            return true;
        }
        return super.keyPressed(tecla, codigo, modificadores);
    }

    @Override
    protected void renderBackground(GuiGraphics dibujo) {
        Estilo.caja(dibujo, getX(), getY(), width, height, Estilo.FONDO_DE_CAMPO,
                isFocused() ? Estilo.DORADO : isHovered() ? Estilo.TENUE : Estilo.BORDE);
    }

    @Override
    protected void renderDecorations(GuiGraphics dibujo) {
        if (scrollbarVisible() && esArchivo) {
            int largo = Math.max(16, height * height / (getInnerHeight() + 8));
            int y = getY() + (int) (scrollAmount() * (height - largo) / Math.max(1, getMaxScrollAmount()));
            dibujo.fill(getX() + width + 2, y, getX() + width + 6, y + largo, Estilo.BORDE);
        }
    }
}
