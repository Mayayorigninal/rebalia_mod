package rebalia.mod.cliente.celular;

import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import rebalia.mod.social.RedSocial;

/** Ayudas de dibujo para {@link AppDeRedSocial}. */
final class VistasDeRedSocial {
    static final String[] ICONOS_REAC = {"+1", "♥", ":D", ":O", ":(", ">:"};
    static final int BOTON = 16;

    private VistasDeRedSocial() {
    }

    static int[] anchosFiltros(Font letra, String[] filtros, int ancho) {
        int[] raw = new int[filtros.length];
        int suma = 0;
        for (int i = 0; i < filtros.length; i++) {
            raw[i] = letra.width(filtros[i]) + 8;
            suma += raw[i];
        }
        int disponible = ancho - 14;
        int usado = 0;
        int[] res = new int[filtros.length];
        for (int i = 0; i < filtros.length; i++) {
            res[i] = i == filtros.length - 1 ? disponible - usado : raw[i] * disponible / suma;
            usado += res[i];
        }
        return res;
    }

    /** Dibuja una pastilla de filtro escalando ligeramente el texto si no cabe completo. */
    static void dibujarPastilla(GuiGraphics dibujo, Font letra, int x, int y, int ancho, int alto,
                                String texto, int color, boolean senalado) {
        Trazos.redondo(dibujo, x, y, x + ancho, y + alto, Math.min(6, alto / 2),
                senalado ? Trazos.masClaro(color) : color);
        int textColor = Trazos.esClaro(color) ? Trazos.NEGRO : Trazos.BLANCO;
        int w = letra.width(texto);
        int maxW = ancho - 4;
        if (w <= maxW) {
            dibujo.drawString(letra, texto, x + (ancho - w) / 2, y + (alto - 8) / 2 + 1, textColor, false);
        } else {
            float esc = Math.max(0.65f, maxW / (float) w);
            dibujo.pose().pushPose();
            dibujo.pose().translate(x + ancho / 2f, y + alto / 2f, 0);
            dibujo.pose().scale(esc, esc, 1f);
            dibujo.drawString(letra, texto, -w / 2, -4, textColor, false);
            dibujo.pose().popPose();
        }
    }

    static int altoDePub(Font letra, int ancho, RedSocial.Publicacion pub) {
        int h = 18;
        if (!pub.texto().isEmpty()) {
            h += letra.split(Component.literal(pub.texto()), ancho - 20).size() * Trazos.RENGLON + 3;
        }
        if (pub.adjunto().hay()) {
            h += 64;
        }
        return h + 34;
    }

    static void dibujarPub(GuiGraphics dibujo, Font letra, int x, int ancho, RedSocial.Publicacion pub,
            int py, int ph, boolean ocultarVecinos) {
        Trazos.redondo(dibujo, x + 4, py, x + ancho - 4, py + ph, 6, Trazos.tarjeta());
        String autor = pub.firma().nombre();
        String hace = EnvioDeFotos.haceTexto(pub.firma().hace());
        int cabe = ancho - 24 - letra.width(hace) - (pub.sePuedeBorrar() ? 11 : 0);
        // Los vecinos van en verde, igual que en los comentarios.
        dibujo.drawString(letra, Trazos.recortar(autor, cabe), x + 9, py + 5,
                pub.firma().cara().isPresent() ? Trazos.VERDE : Trazos.texto(), false);
        dibujo.drawString(letra, hace, x + ancho - letra.width(hace) - (pub.sePuedeBorrar() ? 20 : 9), py + 5, Trazos.secundario(), false);
        if (pub.sePuedeBorrar()) {
            dibujo.drawString(letra, "×", x + ancho - 14, py + 5, Trazos.ROJO, false);
        }
        int cy = py + 17;
        if (!pub.texto().isEmpty()) {
            cy += Trazos.parrafo(dibujo, pub.texto(), x + 9, cy, ancho - 18, Trazos.texto()) + 3;
        }
        if (pub.adjunto().hay()) {
            int mw = ancho - 18;
            dibujo.fill(x + 9, cy, x + 9 + mw, cy + 58, Trazos.senalado());
            EnvioDeFotos.Textura mini = EnvioDeFotos.miniatura(pub.adjunto().album());
            if (mini != null) {
                dibujo.flush();
                float esc = Math.min(mw / (float) mini.ancho(), 58f / mini.alto());
                int dw = Math.max(1, Math.round(mini.ancho() * esc));
                int dh = Math.max(1, Math.round(mini.alto() * esc));
                dibujo.blit(mini.id(), x + 9 + (mw - dw) / 2, cy + (58 - dh) / 2, dw, dh,
                        0, 0, mini.ancho(), mini.alto(), mini.ancho(), mini.alto());
            } else {
                dibujo.drawCenteredString(letra, pub.adjunto().esVideo() ? "▶ Video" : "Foto...", x + 9 + mw / 2, cy + 25, Trazos.secundario());
            }
            if (pub.adjunto().esVideo()) {
                dibujo.drawString(letra, "▶", x + 13, cy + 4, Trazos.BLANCO, false);
            }
            cy += 63;
        }
        int rw = (ancho - 16) / 6;
        for (int i = 0; i < 6; i++) {
            int rx = x + 6 + i * rw;
            int cnt = i < pub.cuentas().reacciones().size() ? pub.cuentas().reacciones().get(i) : 0;
            boolean mia = pub.cuentas().mia() == i;
            dibujo.fill(rx, cy, rx + rw - 1, cy + 13, mia ? Trazos.AZUL : Trazos.senalado());
            String et = ICONOS_REAC[i] + (cnt > 0 ? cnt : "");
            dibujo.drawCenteredString(letra, et, rx + (rw - 1) / 2, cy + 3, mia ? Trazos.BLANCO : Trazos.texto());
        }
        int nCom = pub.cuentas().comentarios() + (ocultarVecinos ? 0 : pub.cuentas().deVecinos());
        dibujo.drawString(letra, "Comentarios (" + nCom + ")", x + 9, cy + 17, Trazos.AZUL, false);
    }

    static void dibujarPublicar(GuiGraphics dibujo, int x, int y, int ancho, int alto, Path fotoElegida, int ratonX, int ratonY) {
        String txtFoto = fotoElegida == null ? "Adjuntar foto/video" : (FotosLocales.esVideo(fotoElegida) ? "Video: " : "Foto: ") + FotosLocales.fecha(fotoElegida);
        Trazos.boton(dibujo, x + 6, y + 80, ancho - 12, BOTON, txtFoto, fotoElegida == null ? Trazos.secundario() : Trazos.AZUL,
                Trazos.dentro(ratonX, ratonY, x + 6, y + 80, ancho - 12, BOTON));
        if (fotoElegida != null) {
            Trazos.boton(dibujo, x + 6, y + 100, ancho - 12, BOTON, "Quitar adjunto", Trazos.ROJO,
                    Trazos.dentro(ratonX, ratonY, x + 6, y + 100, ancho - 12, BOTON));
        }
        Trazos.boton(dibujo, x + 6, y + alto - BOTON - 6, ancho - 12, BOTON, "Publicar", Trazos.VERDE,
                Trazos.dentro(ratonX, ratonY, x + 6, y + alto - BOTON - 6, ancho - 12, BOTON));
    }

    static int dibujarComentarios(GuiGraphics dibujo, Font letra, int x, int y, int ancho, int alto,
            List<RedSocial.Comentario> comentarios, boolean ocultarVecinos, int bajado) {
        int cy = y + 4 - bajado;
        for (RedSocial.Comentario c : comentarios) {
            if (ocultarVecinos && c.firma().cara().isPresent()) {
                continue;
            }
            int h = 15 + letra.split(Component.literal(c.texto()), ancho - 20).size() * Trazos.RENGLON + 4;
            Trazos.redondo(dibujo, x + 4, cy, x + ancho - 4, cy + h, 5, Trazos.tarjeta());
            dibujo.drawString(letra, Trazos.recortar(c.firma().nombre(), ancho - 44), x + 9, cy + 4,
                    c.firma().cara().isPresent() ? Trazos.VERDE : Trazos.AZUL, false);
            if (c.sePuedeBorrar()) {
                dibujo.drawString(letra, "×", x + ancho - 14, cy + 4, Trazos.ROJO, false);
            }
            Trazos.parrafo(dibujo, c.texto(), x + 9, cy + 15, ancho - 18, Trazos.texto());
            cy += h + 4;
        }
        return cy - (y + 4 - bajado);
    }

    static void dibujarAdjunto(GuiGraphics dibujo, Font letra, int x, int y, int ancho, int alto, EnvioDeFotos.Textura cuadroActual) {
        dibujo.fill(x, y, x + ancho, y + alto, Trazos.NEGRO);
        if (cuadroActual != null) {
            dibujo.flush();
            float esc = Math.min((ancho - 4) / (float) cuadroActual.ancho(), (alto - 8) / (float) cuadroActual.alto());
            int dw = Math.max(1, Math.round(cuadroActual.ancho() * esc));
            int dh = Math.max(1, Math.round(cuadroActual.alto() * esc));
            dibujo.blit(cuadroActual.id(), x + (ancho - dw) / 2, y + (alto - dh) / 2, dw, dh, 0, 0,
                    cuadroActual.ancho(), cuadroActual.alto(), cuadroActual.ancho(), cuadroActual.alto());
        } else {
            dibujo.drawCenteredString(letra, "Descargando...", x + ancho / 2, y + alto / 2 - 4, Trazos.BLANCO);
        }
    }

    static int dibujarSelectorFotos(GuiGraphics dibujo, Font letra, int x, int y, int ancho, int alto,
            List<Path> fotosLocales, int bajado, int ratonX, int ratonY) {
        if (fotosLocales.isEmpty()) {
            Trazos.parrafo(dibujo, "No tienes fotos ni videos en la galería.", x + 10, y + 14, ancho - 20, Trazos.secundario());
            return 0;
        }
        int cy = y + 4 - bajado;
        for (Path f : fotosLocales) {
            if (cy + 22 >= y && cy <= y + alto) {
                boolean hover = Trazos.dentro(ratonX, ratonY, x, cy, ancho, 22) && ratonY >= y && ratonY < y + alto;
                Trazos.renglon(dibujo, x, cy, x + ancho, 22, hover);
                dibujo.drawString(letra, Trazos.recortar(FotosLocales.fecha(f), ancho - 16), x + 8, cy + 7, Trazos.texto(), false);
            }
            cy += 22;
        }
        return fotosLocales.size() * 22 + 8;
    }
}
