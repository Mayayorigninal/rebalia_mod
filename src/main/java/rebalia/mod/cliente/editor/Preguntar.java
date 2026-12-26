package rebalia.mod.cliente.editor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Campo;
import rebalia.mod.cliente.piezas.Estilo;

/** Pide un nombre, o que se escoja entre dos o tres botones. */
final class Preguntar extends Emergente {
    private record Respuesta(String texto, int color, Runnable hacer) {
    }

    private static final int ANCHO = 230;
    private final String explicacion;
    private final List<Respuesta> respuestas = new ArrayList<>();
    private Consumer<String> conTexto;
    private String escrito = "";
    private String pista = "";
    private String salida = "Cancelar";

    Preguntar(String titulo, String explicacion) {
        super(titulo, ANCHO, 40 + Boton.letra().split(Component.literal(explicacion), ANCHO - 12).size() * 9 + Estilo.ALTO + 6);
        this.explicacion = explicacion;
    }

    /** Pide un texto. Con Enter o con el botón se acepta. */
    static void texto(String titulo, String explicacion, String inicial, String pista, String aceptar, Consumer<String> hacer) {
        var pregunta = new Preguntar(titulo, explicacion);
        pregunta.conTexto = hacer;
        pregunta.escrito = inicial;
        pregunta.pista = pista;
        pregunta.respuesta(aceptar, Estilo.DORADO, pregunta::aceptar).abrir();
    }

    Preguntar respuesta(String texto, int color, Runnable hacer) {
        respuestas.add(new Respuesta(texto, color, hacer));
        return this;
    }

    /** Lo que dice el botón que solo cierra, o null para que no haya. */
    Preguntar salida(String texto) {
        salida = texto;
        return this;
    }

    private void aceptar() {
        if (!escrito.isBlank()) {
            conTexto.accept(escrito.strip());
        }
    }

    @Override
    void llenar() {
        int abajo = y + alto - Estilo.ALTO - 6;
        if (conTexto != null) {
            var campo = new Campo(escrito, pista, texto -> escrito = texto).ancho(ancho - 12);
            campo.setPosition(x + 6, abajo - Estilo.ALTO - 5);
            // Con todo marcado, escribir reemplaza lo que ya estaba.
            campo.moveCursorToEnd(false);
            campo.setHighlightPos(0);
            addRenderableWidget(campo);
            setInitialFocus(campo);
        }
        int derecha = x + ancho - 6;
        for (Respuesta una : respuestas.reversed()) {
            var boton = Boton.justo(una.texto, () -> responder(una)).color(una.color);
            derecha -= boton.getWidth();
            boton.setPosition(derecha, abajo);
            derecha -= Estilo.ESPACIO;
            addRenderableWidget(boton);
        }
        if (salida != null) {
            var salir = Boton.justo(salida, this::onClose);
            salir.setPosition(x + 6, abajo);
            addRenderableWidget(salir);
        }
    }

    private void responder(Respuesta una) {
        onClose();
        una.hacer.run();
    }

    @Override
    public boolean keyPressed(int tecla, int codigo, int modificadores) {
        if (conTexto != null && (tecla == GLFW.GLFW_KEY_ENTER || tecla == GLFW.GLFW_KEY_KP_ENTER)) {
            responder(respuestas.getFirst());
            return true;
        }
        return super.keyPressed(tecla, codigo, modificadores);
    }

    @Override
    public void renderBackground(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        super.renderBackground(dibujo, ratonX, ratonY, parcial);
        int renglon = y + 19;
        for (FormattedCharSequence texto : font.split(Component.literal(explicacion), ancho - 12)) {
            dibujo.drawString(font, texto, x + 6, renglon, Estilo.TEXTO, false);
            renglon += 9;
        }
    }
}
