package rebalia.mod.cliente.celular;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;
import rebalia.mod.social.RedDeMensajes;

/** Mensajes entre jugadores: contactos, plática con burbujas y envío de fotos desde la galería local. */
final class AppDeMensajes extends PantallaDeApp {
    private enum Vista { CONTACTOS, PLATICA, FOTOS, ADJUNTO }

    private final Lista<RedDeMensajes.Contacto> lista = new Lista<>(30, this::unContacto);
    private Vista vista = Vista.CONTACTOS;
    private UUID con;
    private String nombreCon = "";
    private final List<RedDeMensajes.Mensaje> mensajes = new ArrayList<>();
    private List<Path> fotosLocales = List.of();
    private EnvioDeFotos.Textura grande;
    private int albumViendo;
    private int porSegundoViendo;
    private int indiceCuadro;
    private int ticksVideo;
    private String escrito = "";
    private double bajado;
    private int altoContenido;

    @Override
    protected void alAbrir() {
        mandar(new RedDeMensajes.PedirContactos());
    }

    @Override
    protected void armar() {
        lista.poner(x, y + 2, ancho, alto - 4);
        if (vista == Vista.PLATICA) {
            EditBox campo = agregar(new EditBox(letra, x + 28, y + alto - 18, ancho - 72, 14, Component.literal("Mensaje")));
            campo.setBordered(false);
            campo.setTextColor(Trazos.NEGRO);
            campo.setTextShadow(false);
            campo.setMaxLength(RedDeMensajes.LARGO);
            campo.setValue(escrito);
            campo.setHint(Component.literal("Mensaje"));
            campo.setResponder(t -> escrito = t);
        }
    }

    @Override
    protected void tick() {
        if (vista == Vista.ADJUNTO && albumViendo > 0) {
            List<byte[]> cuadros = EnvioDeFotos.completo(albumViendo);
            if (cuadros != null && !cuadros.isEmpty()) {
                int fps = Math.max(1, porSegundoViendo);
                if (grande == null || (cuadros.size() > 1 && ++ticksVideo >= Math.max(1, 20 / fps))) {
                    ticksVideo = 0;
                    indiceCuadro = (grande == null ? 0 : indiceCuadro + 1) % cuadros.size();
                    if (grande != null) {
                        grande.cerrar();
                    }
                    grande = EnvioDeFotos.decodificar(cuadros.get(indiceCuadro), 480, "rebalia_msg_adj");
                }
            }
        }
    }

    @Override
    protected void recibir(CustomPacketPayload mensaje) {
        if (mensaje instanceof RedDeMensajes.Contactos nuevos) {
            lista.con(nuevos.todos());
        } else if (mensaje instanceof RedDeMensajes.Platica p && con != null && p.con().equals(con)) {
            nombreCon = p.nombre();
            mensajes.clear();
            mensajes.addAll(p.mensajes());
            recalcularYAlFondo();
        } else if (mensaje instanceof RedDeMensajes.Llego llego && con != null && llego.con().equals(con)) {
            mensajes.add(llego.mensaje());
            recalcularYAlFondo();
            if (!llego.mensaje().mio()) {
                mandar(new RedDeMensajes.PedirPlatica(con));
            }
        }
    }

    private void recalcularYAlFondo() {
        int total = 0;
        for (RedDeMensajes.Mensaje m : mensajes) {
            total += altoMensaje(m) + 4;
        }
        altoContenido = total;
        bajado = Math.max(0, total - (alto - 26));
    }

    private int altoMensaje(RedDeMensajes.Mensaje m) {
        int h = 6;
        if (m.adjunto().hay()) {
            h += 54;
        }
        if (!m.texto().isEmpty()) {
            h += letra.split(Component.literal(m.texto()), ancho - 34).size() * Trazos.RENGLON;
        }
        return Math.max(16, h);
    }

    private void cambiar(Vista nueva) {
        if (vista == Vista.ADJUNTO && nueva != Vista.ADJUNTO && grande != null) {
            grande.cerrar();
            grande = null;
        }
        if (nueva == Vista.FOTOS) {
            bajado = 0;
            altoContenido = fotosLocales.size() * 22 + 8;
        }
        vista = nueva;
        celular.rehacer();
    }

    @Override
    protected boolean regresar() {
        if (vista == Vista.FOTOS || vista == Vista.ADJUNTO) {
            cambiar(Vista.PLATICA);
            return true;
        }
        if (vista == Vista.PLATICA) {
            con = null;
            cambiar(Vista.CONTACTOS);
            mandar(new RedDeMensajes.PedirContactos());
            return true;
        }
        return false;
    }

    @Override
    protected String titulo() {
        return switch (vista) {
            case CONTACTOS -> "Mensajes";
            case PLATICA -> nombreCon.isEmpty() ? "Plática" : nombreCon;
            case FOTOS -> "Enviar foto/video";
            case ADJUNTO -> porSegundoViendo > 0 ? "Video" : "Foto";
        };
    }

    @Override
    protected void dibujar(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        switch (vista) {
            case CONTACTOS -> lista.dibujar(this, dibujo, ratonX, ratonY);
            case PLATICA -> dibujarPlatica(dibujo, ratonX, ratonY);
            case FOTOS -> dibujarFotos(dibujo, ratonX, ratonY);
            case ADJUNTO -> dibujarAdjunto(dibujo);
        }
    }

    private void unContacto(GuiGraphics dibujo, RedDeMensajes.Contacto c, int rx, int ry, int rancho) {
        Trazos.circulo(dibujo, rx + 9, ry + 11, 3, c.conectado() ? Trazos.VERDE : Trazos.secundario());
        String hace = EnvioDeFotos.haceTexto(c.hace());
        dibujo.drawString(letra, hace, rx + rancho - letra.width(hace) - 6, ry + 5, Trazos.secundario(), false);
        dibujo.drawString(letra, Trazos.recortar(c.nombre(), rancho - 46), rx + 16, ry + 5, Trazos.texto(), false);
        dibujo.drawString(letra, Trazos.recortar(c.ultimo(), rancho - 36), rx + 16, ry + 17, Trazos.secundario(), false);
        if (c.sinLeer() > 0) {
            Trazos.circulo(dibujo, rx + rancho - 11, ry + 20, 6, Trazos.AZUL);
            dibujo.drawCenteredString(letra, String.valueOf(Math.min(99, c.sinLeer())), rx + rancho - 11, ry + 16, Trazos.BLANCO);
        }
    }

    private void dibujarPlatica(GuiGraphics dibujo, int ratonX, int ratonY) {
        int area = alto - 26;
        recortar(dibujo, x, y, x + ancho, y + area);
        int cy = y + 4 - (int) bajado;
        for (RedDeMensajes.Mensaje m : mensajes) {
            int h = altoMensaje(m);
            int bw = ancho - 24;
            int bx = m.mio() ? x + ancho - bw - 4 : x + 4;
            if (cy + h >= y && cy <= y + area) {
                Trazos.redondo(dibujo, bx, cy, bx + bw, cy + h, 6, m.mio() ? Trazos.AZUL : Trazos.tarjeta());
                int ty = cy + 4;
                if (m.adjunto().hay()) {
                    EnvioDeFotos.Textura mini = EnvioDeFotos.miniatura(m.adjunto().album());
                    dibujo.fill(bx + 4, ty, bx + bw - 4, ty + 48, Trazos.senalado());
                    if (mini != null) {
                        dibujo.flush();
                        float esc = Math.min((bw - 8) / (float) mini.ancho(), 48f / mini.alto());
                        int dw = Math.max(1, Math.round(mini.ancho() * esc));
                        int dh = Math.max(1, Math.round(mini.alto() * esc));
                        dibujo.blit(mini.id(), bx + 4 + (bw - 8 - dw) / 2, ty + (48 - dh) / 2, dw, dh,
                                0, 0, mini.ancho(), mini.alto(), mini.ancho(), mini.alto());
                    }
                    if (m.adjunto().esVideo()) {
                        dibujo.drawString(letra, "▶", bx + 7, ty + 3, Trazos.BLANCO, false);
                    }
                    ty += 52;
                }
                if (!m.texto().isEmpty()) {
                    Trazos.parrafo(dibujo, m.texto(), bx + 5, ty, bw - 10, m.mio() ? Trazos.BLANCO : Trazos.texto());
                }
            }
            cy += h + 4;
        }
        altoContenido = cy - (y + 4 - (int) bajado);
        soltarRecorte(dibujo);

        int by = y + alto - 22;
        Trazos.boton(dibujo, x + 4, by, 20, 18, "+", Trazos.MORADO, Trazos.dentro(ratonX, ratonY, x + 4, by, 20, 18));
        Trazos.redondo(dibujo, x + 26, by, x + ancho - 42, by + 18, 5, Trazos.BLANCO);
        Trazos.boton(dibujo, x + ancho - 40, by, 36, 18, "Ir", Trazos.AZUL,
                Trazos.dentro(ratonX, ratonY, x + ancho - 40, by, 36, 18));
    }

    private void dibujarFotos(GuiGraphics dibujo, int ratonX, int ratonY) {
        if (fotosLocales.isEmpty()) {
            Trazos.parrafo(dibujo, "No tienes fotos ni videos en tu galería.", x + 10, y + 14, ancho - 20, Trazos.secundario());
            return;
        }
        recortar(dibujo, x, y, x + ancho, y + alto);
        int cy = y + 4 - (int) bajado;
        for (Path f : fotosLocales) {
            if (cy + 22 >= y && cy <= y + alto) {
                boolean hover = Trazos.dentro(ratonX, ratonY, x, cy, ancho, 22) && ratonY >= y && ratonY < y + alto;
                Trazos.renglon(dibujo, x, cy, x + ancho, 22, hover);
                dibujo.drawString(letra, Trazos.recortar(FotosLocales.fecha(f), ancho - 16), x + 8, cy + 7, Trazos.texto(), false);
            }
            cy += 22;
        }
        altoContenido = fotosLocales.size() * 22 + 8;
        soltarRecorte(dibujo);
    }

    private void dibujarAdjunto(GuiGraphics dibujo) {
        dibujo.fill(x, y, x + ancho, y + alto, Trazos.NEGRO);
        if (grande != null) {
            dibujo.flush();
            float esc = Math.min((ancho - 4) / (float) grande.ancho(), (alto - 8) / (float) grande.alto());
            int dw = Math.max(1, Math.round(grande.ancho() * esc));
            int dh = Math.max(1, Math.round(grande.alto() * esc));
            dibujo.blit(grande.id(), x + (ancho - dw) / 2, y + (alto - dh) / 2, dw, dh, 0, 0, grande.ancho(), grande.alto(), grande.ancho(), grande.alto());
        } else {
            dibujo.drawCenteredString(letra, "Descargando...", x + ancho / 2, y + alto / 2 - 4, Trazos.BLANCO);
        }
    }

    @Override
    protected boolean clic(double rx, double ry, int boton) {
        if (vista == Vista.CONTACTOS) {
            RedDeMensajes.Contacto c = lista.en(rx, ry);
            if (c != null) {
                con = c.quien();
                nombreCon = c.nombre();
                mensajes.clear();
                mandar(new RedDeMensajes.PedirPlatica(con));
                cambiar(Vista.PLATICA);
                return true;
            }
            return false;
        }
        if (vista == Vista.FOTOS) {
            if (ry < y || ry >= y + alto) {
                return false;
            }
            int cy = y + 4 - (int) bajado;
            for (Path f : fotosLocales) {
                if (Trazos.dentro(rx, ry, x, cy, ancho, 22) && con != null) {
                    EnvioDeFotos.subirFoto(con, escrito.strip(), f);
                    escrito = "";
                    cambiar(Vista.PLATICA);
                    return true;
                }
                cy += 22;
            }
            return false;
        }
        if (vista == Vista.PLATICA) {
            int by = y + alto - 22;
            if (Trazos.dentro(rx, ry, x + 4, by, 20, 18)) {
                fotosLocales = FotosLocales.listar();
                cambiar(Vista.FOTOS);
                return true;
            }
            if (Trazos.dentro(rx, ry, x + ancho - 40, by, 36, 18)) {
                enviarTexto();
                return true;
            }
            int cy = y + 4 - (int) bajado;
            for (RedDeMensajes.Mensaje m : mensajes) {
                int h = altoMensaje(m);
                if (m.adjunto().hay() && ry >= cy + 4 && ry < cy + 52) {
                    albumViendo = m.adjunto().album();
                    porSegundoViendo = m.adjunto().porSegundo();
                    indiceCuadro = 0;
                    ticksVideo = 0;
                    EnvioDeFotos.completo(albumViendo);
                    cambiar(Vista.ADJUNTO);
                    return true;
                }
                cy += h + 4;
            }
        }
        return false;
    }

    private void enviarTexto() {
        String txt = escrito.strip();
        if (con != null && !txt.isEmpty()) {
            mandar(new RedDeMensajes.Escribir(con, txt));
            escrito = "";
            celular.rehacer();
        }
    }

    @Override
    protected boolean tecla(int tecla) {
        if (vista == Vista.PLATICA && (tecla == GLFW.GLFW_KEY_ENTER || tecla == GLFW.GLFW_KEY_KP_ENTER)) {
            enviarTexto();
            return true;
        }
        return false;
    }

    @Override
    protected boolean rueda(double rx, double ry, double cuanto) {
        if (vista == Vista.CONTACTOS) {
            return lista.rueda(cuanto);
        }
        if (vista == Vista.PLATICA) {
            bajado = Mth.clamp(bajado - cuanto * 22, 0, Math.max(0, altoContenido - (alto - 26)));
            return true;
        }
        if (vista == Vista.FOTOS) {
            bajado = Mth.clamp(bajado - cuanto * 22, 0, Math.max(0, altoContenido - alto));
            return true;
        }
        return false;
    }
}
