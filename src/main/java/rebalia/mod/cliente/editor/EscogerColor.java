package rebalia.mod.cliente.editor;

import java.awt.Color;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Campo;
import rebalia.mod.cliente.piezas.Estilo;

/** Elige un color: de los sugeridos, en el cuadro o escribiéndolo. Se ve puesto mientras se elige. */
final class EscogerColor extends Emergente {
    private static final int LADO = 80;
    private static final int CUADRITO = 14;
    private final List<Integer> sugeridos;
    private final IntConsumer alCambiar;
    private final Runnable alCancelar;
    private float tono;
    private float viveza;
    private float luz;
    private Campo escrito;
    private boolean escribiendo;
    private boolean aceptado;
    /** Qué se está arrastrando: 1 el cuadro, 2 la tira de tonos. */
    private int jalando;

    EscogerColor(String titulo, int actual, List<Integer> sugeridos, IntConsumer alCambiar, Runnable alCancelar) {
        super(titulo, 200, 146);
        this.sugeridos = sugeridos;
        this.alCambiar = alCambiar;
        this.alCancelar = alCancelar;
        partir(actual);
    }

    static String escrito(int color) {
        return String.format("#%06x", color & 0xffffff);
    }

    private void partir(int color) {
        float[] partes = Color.RGBtoHSB(color >> 16 & 0xff, color >> 8 & 0xff, color & 0xff, null);
        tono = partes[0];
        viveza = partes[1];
        luz = partes[2];
    }

    private int color() {
        return Mth.hsvToRgb(Math.min(tono, 0.9999f), viveza, luz) & 0xffffff;
    }

    @Override
    void llenar() {
        escrito = new Campo(escrito(color()), "#rrggbb", texto -> {
            if (!escribiendo && texto.matches("#[0-9a-fA-F]{6}")) {
                partir(Integer.parseInt(texto.substring(1), 16));
                alCambiar.accept(color());
            }
        }).ancho(60);
        escrito.setPosition(x + LADO + 30, y + 20);
        addRenderableWidget(escrito);
        int abajo = y + alto - Estilo.ALTO - 6;
        var cancelar = Boton.justo("Cancelar", this::onClose);
        cancelar.setPosition(x + 6, abajo);
        addRenderableWidget(cancelar);
        var listo = Boton.justo("Listo", () -> {
            aceptado = true;
            onClose();
        }).color(Estilo.DORADO);
        listo.setPosition(x + ancho - 6 - listo.getWidth(), abajo);
        addRenderableWidget(listo);
    }

    private void usar() {
        escribiendo = true;
        escrito.setValue(escrito(color()));
        escribiendo = false;
        alCambiar.accept(color());
    }

    private int xDelSugerido(int cual) {
        return x + LADO + 30 + cual % 5 * (CUADRITO + 1);
    }

    private int yDelSugerido(int cual) {
        return y + 42 + cual / 5 * (CUADRITO + 1);
    }

    @Override
    public boolean mouseClicked(double ratonX, double ratonY, int boton) {
        for (int i = 0; i < sugeridos.size(); i++) {
            if (ratonX >= xDelSugerido(i) && ratonX < xDelSugerido(i) + CUADRITO && ratonY >= yDelSugerido(i)
                    && ratonY < yDelSugerido(i) + CUADRITO) {
                partir(sugeridos.get(i));
                usar();
                return true;
            }
        }
        if (ratonY >= y + 20 && ratonY < y + 20 + LADO && ratonX >= x + 6 && ratonX < x + LADO + 22) {
            jalando = ratonX < x + 6 + LADO ? 1 : 2;
            jalar(ratonX, ratonY);
            return true;
        }
        return super.mouseClicked(ratonX, ratonY, boton);
    }

    private void jalar(double ratonX, double ratonY) {
        float alto = Math.clamp((float) (ratonY - y - 20) / (LADO - 1), 0, 1);
        if (jalando == 1) {
            viveza = Math.clamp((float) (ratonX - x - 6) / (LADO - 1), 0, 1);
            luz = 1 - alto;
        } else {
            tono = alto;
        }
        usar();
    }

    @Override
    public boolean mouseDragged(double ratonX, double ratonY, int boton, double deLado, double deAlto) {
        if (jalando > 0) {
            jalar(ratonX, ratonY);
            return true;
        }
        return super.mouseDragged(ratonX, ratonY, boton, deLado, deAlto);
    }

    @Override
    public boolean mouseReleased(double ratonX, double ratonY, int boton) {
        jalando = 0;
        return super.mouseReleased(ratonX, ratonY, boton);
    }

    @Override
    public void onClose() {
        super.onClose();
        if (!aceptado) {
            alCancelar.run();
        }
    }

    @Override
    public void renderBackground(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        super.renderBackground(dibujo, ratonX, ratonY, parcial);
        int arriba = y + 20;
        for (int i = 0; i < LADO; i++) {
            float parte = i / (LADO - 1f);
            dibujo.fillGradient(x + 6 + i, arriba, x + 7 + i, arriba + LADO, 0xff000000 | Mth.hsvToRgb(Math.min(tono, 0.9999f), parte, 1),
                    0xff000000);
            dibujo.fill(x + LADO + 11, arriba + i, x + LADO + 21, arriba + i + 1,
                    0xff000000 | Mth.hsvToRgb(Math.min(parte, 0.9999f), 1, 1));
        }
        int enX = x + 6 + (int) (viveza * (LADO - 1));
        int enY = arriba + (int) ((1 - luz) * (LADO - 1));
        dibujo.renderOutline(enX - 2, enY - 2, 5, 5, luz > 0.5f ? 0xff000000 : 0xffffffff);
        int enTono = arriba + (int) (tono * (LADO - 1));
        dibujo.renderOutline(x + LADO + 10, enTono - 1, 12, 3, 0xffffffff);
        for (int i = 0; i < sugeridos.size(); i++) {
            Estilo.caja(dibujo, xDelSugerido(i), yDelSugerido(i), CUADRITO, CUADRITO, 0xff000000 | sugeridos.get(i),
                    sugeridos.get(i) == color() ? 0xffffffff : Estilo.BORDE);
        }
        Estilo.caja(dibujo, x + LADO + 94, y + 20, 14, Estilo.ALTO, 0xff000000 | color(), Estilo.BORDE);
    }
}
