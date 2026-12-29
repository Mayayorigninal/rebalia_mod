package rebalia.mod.cliente.celular;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import net.minecraft.client.Camera;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;

/** Filtros ligeros de cámara frontal: perro (orejas, nariz, lengua) y ojos kawaii con rubor. */
final class FiltrosCamara {
    enum Filtro {
        NINGUNO("Ninguno"),
        PERRO("Perro"),
        KAWAII("Kawaii");

        final String nombre;

        Filtro(String nombre) {
            this.nombre = nombre;
        }
    }

    /** Lo que mide el filtro respecto a un bloque: la cabeza mide medio bloque. */
    private static final float PARTE_DE_UN_BLOQUE = 0.33f;

    private static Filtro actual = Filtro.NINGUNO;
    /** Qué parte del alto de la pantalla ocupa el filtro. */
    private static volatile float medida = 1 / 14f;

    private FiltrosCamara() {
    }

    /**
     * La cabeza se ve más grande si una pared acerca la cámara, y más chica con el campo de visión abierto. Siempre
     * queda al centro: la cámara de frente apunta a los ojos.
     */
    static void medir(Camera camara, Matrix4f proyeccion) {
        if (camara.getEntity() != null && camara.isDetached()) {
            double lejos = camara.getPosition().distanceTo(camara.getEntity().getEyePosition(camara.getPartialTickTime()));
            medida = Math.clamp((float) (proyeccion.m11() / 2 / Math.max(0.5, lejos)) * PARTE_DE_UN_BLOQUE, 0.02f, 0.5f);
        }
    }

    static Filtro actual() {
        return actual;
    }

    static void poner(Filtro nuevo) {
        actual = nuevo == null ? Filtro.NINGUNO : nuevo;
    }

    static Filtro siguiente() {
        Filtro[] todos = Filtro.values();
        actual = todos[(actual.ordinal() + 1) % todos.length];
        return actual;
    }

    /** Dibuja el filtro sobre el visor en vivo (solo superposición 2D, sin coste de mundo). */
    static void dibujarEnVisor(GuiGraphics dibujo, int w, int h) {
        if (actual == Filtro.NINGUNO) {
            return;
        }
        int cx = w / 2;
        int cy = h / 2;
        int u = Math.max(6, Math.round(h * medida));
        if (actual == Filtro.PERRO) {
            // Orejas caídas pegadas a la cabeza en tercera persona frontal.
            int earX = Math.round(u * 0.85f);
            int earY = cy - Math.round(u * 1.45f);
            int earW = Math.round(u * 0.9f);
            int earH = Math.round(u * 1.35f);
            Trazos.redondo(dibujo, cx - earX - earW / 2, earY, cx - earX + earW / 2, earY + earH, earW / 2, 0xFF6B4226);
            Trazos.redondo(dibujo, cx - earX - earW / 2 + 2, earY + 3, cx - earX + earW / 2 - 2, earY + earH - 3, earW / 3, 0xFFA46A44);
            Trazos.redondo(dibujo, cx + earX - earW / 2, earY, cx + earX + earW / 2, earY + earH, earW / 2, 0xFF6B4226);
            Trazos.redondo(dibujo, cx + earX - earW / 2 + 2, earY + 3, cx + earX + earW / 2 - 2, earY + earH - 3, earW / 3, 0xFFA46A44);
            // Nariz
            int nr = Math.max(4, Math.round(u * 0.28f));
            int ny = cy - Math.round(u * 0.08f);
            Trazos.circulo(dibujo, cx, ny, nr, 0xFF2B1B17);
            Trazos.circulo(dibujo, cx - Math.max(1, nr / 3), ny - Math.max(1, nr / 3), Math.max(1, nr / 3), 0xFF8C7A72);
            // Lengua rosa
            int ty = ny + nr;
            int lw = Math.max(4, Math.round(u * 0.3f));
            int lh = Math.max(8, Math.round(u * 0.58f));
            Trazos.redondo(dibujo, cx - lw, ty, cx + lw, ty + lh, lw, 0xFFFF6B8A);
            dibujo.fill(cx - 1, ty + 2, cx + 1, ty + lh - 2, 0xFFE04C6D);
        } else if (actual == Filtro.KAWAII) {
            int eyeOff = Math.round(u * 0.44f);
            int eyeY = cy - Math.round(u * 0.3f);
            int r = Math.max(5, Math.round(u * 0.34f));
            for (int lado = -1; lado <= 1; lado += 2) {
                int ex = cx + lado * eyeOff;
                // Rubor suave
                Trazos.circulo(dibujo, ex + lado * Math.round(u * 0.2f), eyeY + r + Math.max(2, u / 6), Math.max(3, u / 4), 0x99FF8FAB);
                // Ojo brillante
                Trazos.circulo(dibujo, ex, eyeY, r, 0xFF1E1433);
                Trazos.circulo(dibujo, ex, eyeY + Math.max(1, r / 6), Math.max(3, r * 3 / 4), 0xFF5D3FD3);
                Trazos.circulo(dibujo, ex, eyeY, Math.max(2, r / 2), 0xFF160E24);
                Trazos.circulo(dibujo, ex - r / 3, eyeY - r / 3, Math.max(1, r / 3), Trazos.BLANCO);
                Trazos.circulo(dibujo, ex + r / 3, eyeY + r / 4, Math.max(1, r / 5), Trazos.BLANCO);
            }
        }
    }

    /** Estampa el filtro elegido en la imagen capturada (se llama fuera del hilo principal). */
    static void estampar(BufferedImage img, Filtro filtro) {
        if (filtro == null || filtro == Filtro.NINGUNO) {
            return;
        }
        int w = img.getWidth();
        int h = img.getHeight();
        int cx = w / 2;
        int cy = h / 2;
        int u = Math.max(6, Math.round(h * medida));
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (filtro == Filtro.PERRO) {
            int earX = Math.round(u * 0.85f);
            int earY = cy - Math.round(u * 1.45f);
            int earW = Math.round(u * 0.9f);
            int earH = Math.round(u * 1.35f);
            g.setColor(new Color(0x6B4226));
            g.fillRoundRect(cx - earX - earW / 2, earY, earW, earH, earW, earW);
            g.fillRoundRect(cx + earX - earW / 2, earY, earW, earH, earW, earW);
            g.setColor(new Color(0xA46A44));
            g.fillRoundRect(cx - earX - earW / 2 + 3, earY + 4, earW - 6, earH - 8, earW / 2, earW / 2);
            g.fillRoundRect(cx + earX - earW / 2 + 3, earY + 4, earW - 6, earH - 8, earW / 2, earW / 2);

            int nr = Math.max(5, Math.round(u * 0.28f));
            int ny = cy - Math.round(u * 0.08f);
            g.setColor(new Color(0x2B1B17));
            g.fillOval(cx - nr, ny - nr, nr * 2, nr * 2);
            g.setColor(new Color(0x8C7A72));
            g.fillOval(cx - nr / 2, ny - nr / 2, Math.max(2, nr / 2), Math.max(2, nr / 2));

            int ty = ny + nr - 1;
            int lw = Math.max(5, Math.round(u * 0.3f));
            int lh = Math.max(9, Math.round(u * 0.58f));
            g.setColor(new Color(0xFF6B8A));
            g.fillRoundRect(cx - lw, ty, lw * 2, lh, lw * 2, lw * 2);
            g.setColor(new Color(0xE04C6D));
            g.setStroke(new BasicStroke(Math.max(1.5f, u / 16f)));
            g.drawLine(cx, ty + 3, cx, ty + lh - 4);
        } else if (filtro == Filtro.KAWAII) {
            int eyeOff = Math.round(u * 0.44f);
            int eyeY = cy - Math.round(u * 0.3f);
            int r = Math.max(6, Math.round(u * 0.34f));
            for (int lado = -1; lado <= 1; lado += 2) {
                int ex = cx + lado * eyeOff;
                int br = Math.max(4, u / 4);
                g.setColor(new Color(0xFF, 0x8F, 0xAB, 0x99));
                g.fillOval(ex + lado * Math.round(u * 0.2f) - br, eyeY + r, br * 2, Math.max(4, br));
                g.setColor(new Color(0x1E1433));
                g.fillOval(ex - r, eyeY - r, r * 2, r * 2);
                int r2 = Math.max(4, r * 3 / 4);
                g.setColor(new Color(0x5D3FD3));
                g.fillOval(ex - r2, eyeY - r2 + r / 6, r2 * 2, r2 * 2);
                int r3 = Math.max(2, r / 2);
                g.setColor(new Color(0x160E24));
                g.fillOval(ex - r3, eyeY - r3, r3 * 2, r3 * 2);
                int rh = Math.max(2, r / 3);
                g.setColor(Color.WHITE);
                g.fillOval(ex - r / 3 - rh / 2, eyeY - r / 3 - rh / 2, rh * 2, rh * 2);
                int rh2 = Math.max(1, r / 5);
                g.fillOval(ex + r / 3 - rh2 / 2, eyeY + r / 4 - rh2 / 2, rh2 * 2, rh2 * 2);
            }
        }
        g.dispose();
    }
}
