package rebalia.mod.cliente.piezas;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/** Los colores y las medidas de las ventanas, los mismos de la de diálogo. */
public final class Estilo {
    public static final int FONDO = 0xf2_1a130e;
    public static final int FONDO_DEL_PANEL = 0xff_231a13;
    public static final int FONDO_DE_CAJA = 0xff_2c2119;
    public static final int FONDO_DE_CAMPO = 0xff_120d09;
    public static final int BORDE = 0xff_5c4a35;
    public static final int DORADO = 0xff_e0b05c;
    public static final int TEXTO = 0xff_f0e8da;
    public static final int TENUE = 0xff_9a8c78;
    public static final int APAGADO = 0xff_6b6054;
    public static final int ERROR = 0xff_e07a5c;
    public static final int BIEN = 0xff_9cc46a;

    /** Lo que mide un botón o un campo de un renglón. */
    public static final int ALTO = 15;
    public static final int ESPACIO = 3;

    private Estilo() {
    }

    public static void caja(GuiGraphics dibujo, int x, int y, int ancho, int alto, int fondo, int borde) {
        // Los dos en un solo envío a la tarjeta de video.
        dibujo.drawManaged(() -> {
            dibujo.fill(x, y, x + ancho, y + alto, borde);
            dibujo.fill(x + 1, y + 1, x + ancho - 1, y + alto - 1, fondo);
        });
    }

    /** La barra de una lista que no cabe entera. Si cabe, no dibuja nada. */
    public static void barra(GuiGraphics dibujo, int x, int y, int alto, int total, int desplazo) {
        if (total > alto) {
            int largo = Math.max(16, alto * alto / total);
            int suyo = y + (alto - largo) * desplazo / (total - alto);
            dibujo.fill(x, y, x + 3, y + alto, FONDO_DE_CAMPO);
            dibujo.fill(x, suyo, x + 3, suyo + largo, DORADO);
        }
    }

    /** El texto que cabe en ese ancho, con «…» si sobra. */
    public static FormattedCharSequence recortar(Font letra, String texto, int ancho) {
        if (letra.width(texto) <= ancho) {
            return FormattedCharSequence.forward(texto, Style.EMPTY);
        }
        return Language.getInstance().getVisualOrder(FormattedText.of(
                letra.plainSubstrByWidth(texto, Math.max(0, ancho - letra.width("…"))) + "…"));
    }
}
