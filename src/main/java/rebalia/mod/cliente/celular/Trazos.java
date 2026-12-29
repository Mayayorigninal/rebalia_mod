// Origen: Blockphone, common/src/main/java/dev/blockphone/api/client/PhoneUi.java
package rebalia.mod.cliente.celular;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FastColor;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;
import rebalia.mod.cliente.AjustesDelCliente;

/** Los colores del celular y cómo se dibujan sus formas, para que todas las aplicaciones se vean iguales. */
public final class Trazos {
    public static final int BLANCO = 0xFFFFFFFF;
    public static final int NEGRO = 0xFF000000;
    public static final int AZUL = 0xFF0A84FF;
    public static final int VERDE = 0xFF34C759;
    public static final int ROJO = 0xFFFF3B30;
    public static final int NARANJA = 0xFFFF9500;
    public static final int AMARILLO = 0xFFFFCC00;
    public static final int MORADO = 0xFFAF52DE;
    public static final int GRIS = 0xFF8E8E93;
    /** El fondo de las listas. */
    public static final int FONDO = 0xFFF2F2F7;
    public static final int RAYA = 0xFFD1D1D6;
    /** Lo que está bajo el ratón. */
    public static final int SENALADO = 0xFFE5E5EA;

    /** Alto de cada renglón de texto. */
    public static final int RENGLON = 10;

    private Trazos() {
    }

    public static boolean oscuro() {
        return AjustesDelCliente.CELULAR_OSCURO.get();
    }

    public static int fondo() {
        return oscuro() ? 0xFF1C1C1E : FONDO;
    }

    public static int tarjeta() {
        return oscuro() ? 0xFF2C2C2E : BLANCO;
    }

    public static int texto() {
        return oscuro() ? 0xFFF2F2F7 : NEGRO;
    }

    public static int secundario() {
        return oscuro() ? 0xFFA0A0A8 : GRIS;
    }

    public static int raya() {
        return oscuro() ? 0xFF3A3A3C : RAYA;
    }

    public static int senalado() {
        return oscuro() ? 0xFF3A3A3C : SENALADO;
    }

    public static int cielo() {
        return oscuro() ? 0xFF1B2B44 : 0xFF3A6EA5;
    }

    public static int suelo() {
        return oscuro() ? 0xFF361F54 : 0xFF9B5DE5;
    }

    public static Font letra() {
        return Minecraft.getInstance().font;
    }

    public static boolean dentro(double ratonX, double ratonY, int x, int y, int ancho, int alto) {
        return ratonX >= x && ratonX < x + ancho && ratonY >= y && ratonY < y + alto;
    }

    /** Escalones por punto en lo redondo: tan finos como deje la pantalla. */
    private static int escalones() {
        return Math.clamp(Nitidez.puntos(), 1, 4);
    }

    /** Un rectángulo con las esquinas redondas. */
    public static void redondo(GuiGraphics dibujo, int x1, int y1, int x2, int y2, int radio, int color) {
        int r = Math.clamp(radio, 0, Math.max(0, Math.min(x2 - x1, y2 - y1) / 2));
        int s = escalones();
        var formas = new Formas(dibujo, color);
        formas.poner(x1 + r, y1, x2 - r, y2);
        formas.poner(x1, y1 + r, x1 + r, y2 - r);
        formas.poner(x2 - r, y1 + r, x2, y2 - r);
        for (int i = 0; i < r * s; i++) {
            float arriba = i / (float) s;
            float abajo = (i + 1) / (float) s;
            float metido = metido(r, i, s);
            formas.poner(x1 + metido, y1 + arriba, x1 + r, y1 + abajo);
            formas.poner(x2 - r, y1 + arriba, x2 - metido, y1 + abajo);
            formas.poner(x1 + metido, y2 - abajo, x1 + r, y2 - arriba);
            formas.poner(x2 - r, y2 - abajo, x2 - metido, y2 - arriba);
        }
    }

    /** Pinta lo que queda fuera de una esquina redonda, para redondear algo que ya se dibujó cuadrado. */
    static void taparEsquinas(GuiGraphics dibujo, int x1, int y1, int x2, int y2, int radio, int color) {
        int s = escalones();
        var formas = new Formas(dibujo, color);
        for (int i = 0; i < radio * s; i++) {
            float arriba = i / (float) s;
            float abajo = (i + 1) / (float) s;
            float metido = metido(radio, i, s);
            formas.poner(x1, y1 + arriba, x1 + metido, y1 + abajo);
            formas.poner(x2 - metido, y1 + arriba, x2, y1 + abajo);
            formas.poner(x1, y2 - abajo, x1 + metido, y2 - arriba);
            formas.poner(x2 - metido, y2 - abajo, x2, y2 - arriba);
        }
    }

    /** Cuánto se mete el escalón i de una esquina, contando desde afuera. */
    private static float metido(int radio, int i, int s) {
        double falta = radio - (i + 0.5) / s;
        return Math.round((radio - Math.sqrt(radio * (double) radio - falta * falta)) * s) / (float) s;
    }

    public static void circulo(GuiGraphics dibujo, int centroX, int centroY, int radio, int color) {
        redondo(dibujo, centroX - radio, centroY - radio, centroX + radio, centroY + radio, radio, color);
    }

    /** Junta los rectángulos de una forma con lo que ya se iba a dibujar, en vez de mandarlos uno por uno. */
    private record Formas(Matrix4f lugar, VertexConsumer donde, int color) {
        Formas(GuiGraphics dibujo, int color) {
            this(dibujo.pose().last().pose(), dibujo.bufferSource().getBuffer(RenderType.gui()), color);
        }

        void poner(float x1, float y1, float x2, float y2) {
            if (x2 > x1 && y2 > y1) {
                donde.addVertex(lugar, x1, y1, 0).setColor(color);
                donde.addVertex(lugar, x1, y2, 0).setColor(color);
                donde.addVertex(lugar, x2, y2, 0).setColor(color);
                donde.addVertex(lugar, x2, y1, 0).setColor(color);
            }
        }
    }

    /** Un botón. Al hacer clic, se pregunta con {@link #dentro} y las mismas medidas. */
    public static void boton(GuiGraphics dibujo, int x, int y, int ancho, int alto, String dice, int color, boolean senalado) {
        redondo(dibujo, x, y, x + ancho, y + alto, Math.min(6, alto / 2), senalado ? masClaro(color) : color);
        String cabe = recortar(dice, ancho - 4);
        dibujo.drawString(letra(), cabe, x + (ancho - letra().width(cabe)) / 2, y + (alto - 8) / 2 + 1, esClaro(color) ? NEGRO : BLANCO, false);
    }

    /** El fondo de un renglón de lista, con su raya abajo. */
    public static void renglon(GuiGraphics dibujo, int x1, int y, int x2, int alto, boolean senalado) {
        dibujo.fill(x1, y, x2, y + alto, senalado ? senalado() : tarjeta());
        dibujo.fill(x1 + 6, y + alto - 1, x2, y + alto, raya());
    }

    /** Un texto en los renglones que haga falta. Devuelve cuánto mide de alto. */
    public static int parrafo(GuiGraphics dibujo, String texto, int x, int y, int ancho, int color) {
        List<FormattedCharSequence> renglones = letra().split(Component.literal(texto), ancho);
        for (int i = 0; i < renglones.size(); i++) {
            dibujo.drawString(letra(), renglones.get(i), x, y + i * RENGLON, color, false);
        }
        return renglones.size() * RENGLON;
    }

    /** Lo mismo, pero en dos renglones a lo más: lo que falte se corta con tres puntos. */
    public static void dosRenglones(GuiGraphics dibujo, String texto, int x, int y, int ancho, int color) {
        int corte = letra().getSplitter().splitLines(texto, ancho, Style.EMPTY).getFirst().getString().length();
        dibujo.drawString(letra(), texto.substring(0, corte), x, y, color, false);
        dibujo.drawString(letra(), recortar(texto.substring(corte).strip(), ancho), x, y + RENGLON, color, false);
    }

    /** Ese texto, o lo que quepa de él y tres puntos. */
    public static String recortar(String texto, int ancho) {
        return letra().width(texto) <= ancho ? texto
                : letra().plainSubstrByWidth(texto, Math.max(0, ancho - letra().width("..."))) + "...";
    }

    static int masClaro(int color) {
        return FastColor.ARGB32.lerp(0.2f, color, color | 0xFFFFFF);
    }

    /** Si encima se lee mejor con letra negra. */
    static boolean esClaro(int color) {
        return (color >> 16 & 0xFF) * 299 + (color >> 8 & 0xFF) * 587 + (color & 0xFF) * 114 > 160_000;
    }
}
