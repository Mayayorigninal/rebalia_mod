package rebalia.mod.cliente.editor;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/** Los colores y las medidas del editor, los mismos de la ventana de diálogo. */
final class Estilo {
    static final int FONDO = 0xf2_1a130e;
    static final int FONDO_DEL_PANEL = 0xff_231a13;
    static final int FONDO_DE_CAJA = 0xff_2c2119;
    static final int FONDO_DE_CAMPO = 0xff_120d09;
    static final int BORDE = 0xff_5c4a35;
    static final int DORADO = 0xff_e0b05c;
    static final int TEXTO = 0xff_f0e8da;
    static final int TENUE = 0xff_9a8c78;
    static final int APAGADO = 0xff_6b6054;
    static final int ERROR = 0xff_e07a5c;
    static final int BIEN = 0xff_9cc46a;

    /** Lo que mide un botón o un campo de un renglón. */
    static final int ALTO = 15;
    static final int ESPACIO = 3;

    private Estilo() {
    }

    static void caja(GuiGraphics dibujo, int x, int y, int ancho, int alto, int fondo, int borde) {
        dibujo.fill(x, y, x + ancho, y + alto, borde);
        dibujo.fill(x + 1, y + 1, x + ancho - 1, y + alto - 1, fondo);
    }

    /** El texto que cabe en ese ancho, con «…» si sobra. */
    static FormattedCharSequence recortar(Font letra, String texto, int ancho) {
        if (letra.width(texto) <= ancho) {
            return FormattedCharSequence.forward(texto, Style.EMPTY);
        }
        return Language.getInstance().getVisualOrder(FormattedText.of(
                letra.plainSubstrByWidth(texto, Math.max(0, ancho - letra.width("…"))) + "…"));
    }
}
