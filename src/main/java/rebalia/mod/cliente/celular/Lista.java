package rebalia.mod.cliente.celular;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** Renglones que se recorren con la rueda. La usan casi todas las aplicaciones. */
final class Lista<T> {
    /** Cómo se dibuja un renglón. Su fondo ya está pintado. */
    interface Dibujante<T> {
        void dibujar(GuiGraphics dibujo, T cual, int x, int y, int ancho);
    }

    private final int altoDeRenglon;
    private final Dibujante<T> dibujante;
    private List<T> todos = List.of();
    private double bajado;
    private int x;
    private int y;
    private int ancho;
    private int alto;

    Lista(int altoDeRenglon, Dibujante<T> dibujante) {
        this.altoDeRenglon = altoDeRenglon;
        this.dibujante = dibujante;
    }

    void poner(int x, int y, int ancho, int alto) {
        this.x = x;
        this.y = y;
        this.ancho = ancho;
        this.alto = alto;
        mover(0);
    }

    void con(List<T> nuevos) {
        todos = nuevos;
        mover(0);
    }

    private void mover(double cuanto) {
        bajado = Mth.clamp(bajado + cuanto, 0, Math.max(0, todos.size() * altoDeRenglon - alto));
    }

    boolean rueda(double cuanto) {
        mover(-cuanto * altoDeRenglon);
        return true;
    }

    void dibujar(PantallaDeApp pantalla, GuiGraphics dibujo, int ratonX, int ratonY) {
        pantalla.recortar(dibujo, x, y, x + ancho, y + alto);
        int primero = (int) bajado / altoDeRenglon;
        T senalado = en(ratonX, ratonY);
        for (int i = primero; i < todos.size() && i * altoDeRenglon - bajado < alto; i++) {
            int aqui = y + (int) (i * altoDeRenglon - bajado);
            Trazos.renglon(dibujo, x, aqui, x + ancho, altoDeRenglon, todos.get(i) == senalado);
            dibujante.dibujar(dibujo, todos.get(i), x, aqui, ancho);
        }
        int entero = todos.size() * altoDeRenglon;
        if (entero > alto) {
            int largo = Math.max(12, alto * alto / entero);
            int desde = y + (int) ((alto - largo) * bajado / (entero - alto));
            dibujo.fill(x + ancho - 2, desde, x + ancho, desde + largo, Trazos.GRIS);
        }
        pantalla.soltarRecorte(dibujo);
    }

    /** El que está bajo el ratón, o null. */
    T en(double ratonX, double ratonY) {
        if (!Trazos.dentro(ratonX, ratonY, x, y, ancho, alto)) {
            return null;
        }
        int cual = (int) ((ratonY - y + bajado) / altoDeRenglon);
        return cual < todos.size() ? todos.get(cual) : null;
    }
}
