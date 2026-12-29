package rebalia.mod.cliente.celular;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import rebalia.mod.llamadas.Fase;
import rebalia.mod.llamadas.RedDeLlamadas;
import rebalia.mod.llamadas.Video;
import rebalia.mod.social.RedDeMensajes;

/** Llamadas y videollamadas: contactos, timbre entrante, modo ligero con pose suavizada y video real. */
final class AppDeLlamadas extends PantallaDeApp {
    private static final int BOTON = 18;

    private final Lista<RedDeMensajes.Contacto> lista = new Lista<>(28, this::unContacto);
    private boolean hayContactos;

    @Override
    protected void alAbrir() {
        if (EstadoDeLlamada.actual() == null || EstadoDeLlamada.actual().fase() == Fase.TERMINO.ordinal()) {
            mandar(new RedDeMensajes.PedirContactos());
        }
    }

    @Override
    protected void armar() {
        lista.poner(x, y + 2, ancho, alto - 4);
    }

    @Override
    protected void recibir(CustomPacketPayload mensaje) {
        if (mensaje instanceof RedDeMensajes.Contactos nuevos) {
            hayContactos = !nuevos.todos().isEmpty();
            lista.con(nuevos.todos());
        }
    }

    @Override
    protected String titulo() {
        var est = EstadoDeLlamada.actual();
        if (est == null) {
            return "Llamadas";
        }
        return switch (faseDe(est.fase())) {
            case ENTRA -> "Llamada entrante";
            case SUENA -> "Llamando...";
            case EN_LLAMADA -> "En llamada " + tiempo(est.segundos());
            case TERMINO -> "Llamada finalizada";
        };
    }

    @Override
    protected void dibujar(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        var est = EstadoDeLlamada.actual();
        if (est == null) {
            if (hayContactos) {
                lista.dibujar(this, dibujo, ratonX, ratonY);
            } else {
                Trazos.parrafo(dibujo, "No hay otros jugadores conectados.", x + 10, y + 14, ancho - 20, Trazos.secundario());
            }
            return;
        }
        switch (faseDe(est.fase())) {
            case ENTRA -> dibujarEntrante(dibujo, est, ratonX, ratonY);
            case SUENA, EN_LLAMADA -> dibujarActiva(dibujo, est, ratonX, ratonY);
            case TERMINO -> dibujarTermino(dibujo, est, ratonX, ratonY);
        }
    }

    private void unContacto(GuiGraphics dibujo, RedDeMensajes.Contacto cual, int rx, int ry, int rancho) {
        Trazos.circulo(dibujo, rx + 10, ry + 14, 3, cual.conectado() ? Trazos.VERDE : Trazos.secundario());
        dibujo.drawString(letra, Trazos.recortar(cual.nombre(), rancho - 54), rx + 18, ry + 10, Trazos.texto(), false);
        String estado = cual.conectado() ? "Llamar" : "Fuera";
        dibujo.drawString(letra, estado, rx + rancho - letra.width(estado) - 6, ry + 10,
                cual.conectado() ? Trazos.VERDE : Trazos.secundario(), false);
    }

    private void dibujarEntrante(GuiGraphics dibujo, RedDeLlamadas.Estado est, int ratonX, int ratonY) {
        String nombre = otro(est);
        Trazos.redondo(dibujo, x + 8, y + 18, x + ancho - 8, y + 92, 8, Trazos.tarjeta());
        Trazos.circulo(dibujo, x + ancho / 2, y + 46, 16, Trazos.AZUL);
        String ini = nombre.isEmpty() ? "?" : nombre.substring(0, 1).toUpperCase();
        dibujo.drawCenteredString(letra, ini, x + ancho / 2, y + 42, Trazos.BLANCO);
        dibujo.drawCenteredString(letra, Trazos.recortar(nombre, ancho - 24), x + ancho / 2, y + 72, Trazos.texto());
        if (!est.limites().hayVoz()) {
            Trazos.parrafo(dibujo, "Esta llamada no tiene voz: al servidor le falta el mod de voz.", x + 10, y + 104, ancho - 20, Trazos.NARANJA);
        }
        int by = y + alto - BOTON - 10;
        int half = (ancho - 18) / 2;
        Trazos.boton(dibujo, x + 6, by, half, BOTON + 4, "Rechazar", Trazos.ROJO,
                Trazos.dentro(ratonX, ratonY, x + 6, by, half, BOTON + 4));
        Trazos.boton(dibujo, x + 12 + half, by, half, BOTON + 4, "Contestar", Trazos.VERDE,
                Trazos.dentro(ratonX, ratonY, x + 12 + half, by, half, BOTON + 4));
    }

    private void dibujarActiva(GuiGraphics dibujo, RedDeLlamadas.Estado est, int ratonX, int ratonY) {
        int cy = y + 2;
        if (!est.limites().hayVoz()) {
            dibujo.drawString(letra, "Esta llamada no tiene voz", x + 5, cy, Trazos.NARANJA, false);
            cy += 11;
        }
        List<RedDeLlamadas.Persona> personas = est.personas();
        RedDeLlamadas.Persona yo = personas.isEmpty() ? null : personas.getFirst();
        boolean mic = yo != null && yo.microfono();
        int vid = yo == null ? 0 : yo.video();
        boolean mostrarFiltro = vid == Video.REAL.ordinal() && EstadoDeLlamada.frontal();
        int reservaAbajo = mostrarFiltro ? 66 : 46;
        int areaAlto = y + alto - reservaAbajo - cy;
        if (personas.size() <= 2) {
            RedDeLlamadas.Persona muestra = personas.size() == 2 ? personas.get(1) : personas.getFirst();
            dibujarPersona(dibujo, muestra, x + 5, cy, ancho - 10, Math.max(54, areaAlto));
        } else {
            int ph = Math.max(44, (areaAlto - 4) / 2);
            for (int i = 0; i < Math.min(4, personas.size()); i++) {
                int pw = (ancho - 14) / 2;
                int px = x + 5 + (i % 2) * (pw + 4);
                int py = cy + (i / 2) * (ph + 4);
                dibujarPersona(dibujo, personas.get(i), px, py, pw, ph);
            }
        }
        if (!est.dicho().isEmpty()) {
            dibujo.drawString(letra, Trazos.recortar(est.dicho(), ancho - 10), x + 5, y + alto - reservaAbajo - 10, Trazos.NARANJA, false);
        }

        int by1 = y + alto - 42;
        int by2 = y + alto - 20;
        int half = (ancho - 16) / 2;
        if (mostrarFiltro) {
            int byf = by1 - 20;
            FiltrosCamara.Filtro f = FiltrosCamara.actual();
            Trazos.boton(dibujo, x + 6, byf, ancho - 12, BOTON, "Filtro: " + f.nombre,
                    f == FiltrosCamara.Filtro.NINGUNO ? Trazos.secundario() : Trazos.NARANJA,
                    Trazos.dentro(ratonX, ratonY, x + 6, byf, ancho - 12, BOTON));
        }
        Trazos.boton(dibujo, x + 6, by1, half, BOTON, mic ? "Mic: Sí" : "Mic: No", mic ? Trazos.AZUL : Trazos.secundario(),
                Trazos.dentro(ratonX, ratonY, x + 6, by1, half, BOTON));
        String txtVid = vid == Video.REAL.ordinal() ? EstadoDeLlamada.frontal() ? "Frontal" : "Trasera"
                : vid == Video.LIGERO.ordinal() ? "Personaje" : "Sin video";
        Trazos.boton(dibujo, x + 10 + half, by1, half, BOTON, txtVid,
                vid == Video.APAGADO.ordinal() ? Trazos.secundario() : Trazos.MORADO,
                Trazos.dentro(ratonX, ratonY, x + 10 + half, by1, half, BOTON));
        Trazos.boton(dibujo, x + 6, by2, ancho - 12, BOTON, "Colgar", Trazos.ROJO,
                Trazos.dentro(ratonX, ratonY, x + 6, by2, ancho - 12, BOTON));
    }

    private void dibujarPersona(GuiGraphics dibujo, RedDeLlamadas.Persona p, int px, int py, int pw, int ph) {
        Trazos.redondo(dibujo, px, py, px + pw, py + ph, 6, Trazos.tarjeta());
        EnvioDeFotos.Textura tex = p.video() == Video.REAL.ordinal() ? EstadoDeLlamada.cuadro(p.quien()) : null;
        if (tex != null) {
            dibujo.flush();
            float esc = Math.min((pw - 4) / (float) tex.ancho(), (ph - 16) / (float) tex.alto());
            int dw = Math.max(1, Math.round(tex.ancho() * esc));
            int dh = Math.max(1, Math.round(tex.alto() * esc));
            dibujo.blit(tex.id(), px + (pw - dw) / 2, py + 2 + (ph - 16 - dh) / 2, dw, dh, 0, 0, tex.ancho(), tex.alto(), tex.ancho(), tex.alto());
        } else if (p.video() == Video.LIGERO.ordinal()) {
            recortar(dibujo, px + 2, py + 2, px + pw - 2, py + ph - 14);
            Retrato.dibujar(dibujo, p.quien(), p.nombre(), EstadoDeLlamada.pose(p.quien()), px + 2, py + 2, pw - 4, ph - 16);
            soltarRecorte(dibujo);
        } else {
            Trazos.circulo(dibujo, px + pw / 2, py + ph / 2 - 6, 12, Trazos.secundario());
            String ini = p.nombre().isEmpty() ? "?" : p.nombre().substring(0, 1).toUpperCase();
            dibujo.drawCenteredString(letra, ini, px + pw / 2, py + ph / 2 - 10, Trazos.BLANCO);
        }
        String pie = p.nombre() + (p.entro() ? "" : "…");
        String cabe = Trazos.recortar(pie, pw - 8);
        dibujo.drawString(letra, cabe, px + (pw - letra.width(cabe)) / 2, py + ph - 12, Trazos.texto(), false);
    }

    private void dibujarTermino(GuiGraphics dibujo, RedDeLlamadas.Estado est, int ratonX, int ratonY) {
        Trazos.redondo(dibujo, x + 6, y + 18, x + ancho - 6, y + 72, 6, Trazos.tarjeta());
        Trazos.parrafo(dibujo, est.dicho().isEmpty() ? "La llamada terminó." : est.dicho(), x + 12, y + 28, ancho - 24, Trazos.texto());
        int by = y + alto - BOTON - 8;
        Trazos.boton(dibujo, x + 6, by, ancho - 12, BOTON, "Volver a contactos", Trazos.AZUL,
                Trazos.dentro(ratonX, ratonY, x + 6, by, ancho - 12, BOTON));
    }

    @Override
    protected boolean clic(double ratonX, double ratonY, int boton) {
        var est = EstadoDeLlamada.actual();
        if (est == null) {
            RedDeMensajes.Contacto c = lista.en(ratonX, ratonY);
            if (c != null) {
                mandar(new RedDeLlamadas.Marcar(c.quien()));
                return true;
            }
            return false;
        }
        switch (faseDe(est.fase())) {
            case ENTRA -> {
                int by = y + alto - BOTON - 10;
                int half = (ancho - 18) / 2;
                if (Trazos.dentro(ratonX, ratonY, x + 6, by, half, BOTON + 4)) {
                    mandar(new RedDeLlamadas.Contestar(est.llamada(), false));
                    return true;
                }
                if (Trazos.dentro(ratonX, ratonY, x + 12 + half, by, half, BOTON + 4)) {
                    mandar(new RedDeLlamadas.Contestar(est.llamada(), true));
                    return true;
                }
            }
            case SUENA, EN_LLAMADA -> {
                RedDeLlamadas.Persona yo = est.personas().isEmpty() ? null : est.personas().getFirst();
                boolean mic = yo != null && yo.microfono();
                int vid = yo == null ? 0 : yo.video();
                String filtro = yo == null ? "" : yo.filtro();
                int by1 = y + alto - 42;
                int by2 = y + alto - 20;
                int half = (ancho - 16) / 2;
                if (vid == Video.REAL.ordinal() && EstadoDeLlamada.frontal()
                        && Trazos.dentro(ratonX, ratonY, x + 6, by1 - 20, ancho - 12, BOTON)) {
                    FiltrosCamara.Filtro sig = FiltrosCamara.siguiente();
                    mandar(new RedDeLlamadas.Poner(mic, vid, sig == FiltrosCamara.Filtro.NINGUNO ? "" : sig.nombre));
                    return true;
                }
                if (Trazos.dentro(ratonX, ratonY, x + 6, by1, half, BOTON)) {
                    mandar(new RedDeLlamadas.Poner(!mic, vid, filtro));
                    return true;
                }
                if (Trazos.dentro(ratonX, ratonY, x + 10 + half, by1, half, BOTON)) {
                    // Sin video, su personaje, cámara frontal y cámara trasera.
                    if (vid == Video.REAL.ordinal() && EstadoDeLlamada.frontal()) {
                        EstadoDeLlamada.ponerFrontal(false);
                        return true;
                    }
                    EstadoDeLlamada.ponerFrontal(true);
                    int sig = (vid + 1) % Video.values().length;
                    mandar(new RedDeLlamadas.Poner(mic, sig, filtro));
                    return true;
                }
                if (Trazos.dentro(ratonX, ratonY, x + 6, by2, ancho - 12, BOTON)) {
                    mandar(new RedDeLlamadas.Contestar(est.llamada(), false));
                    return true;
                }
            }
            case TERMINO -> {
                int by = y + alto - BOTON - 8;
                if (Trazos.dentro(ratonX, ratonY, x + 6, by, ancho - 12, BOTON)) {
                    EstadoDeLlamada.olvidarTermino();
                    mandar(new RedDeMensajes.PedirContactos());
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    protected boolean rueda(double ratonX, double ratonY, double cuanto) {
        return EstadoDeLlamada.actual() == null && lista.rueda(cuanto);
    }

    private static String otro(RedDeLlamadas.Estado est) {
        return est.personas().size() > 1 ? est.personas().get(1).nombre()
                : est.personas().isEmpty() ? "Alguien" : est.personas().getFirst().nombre();
    }

    private static Fase faseDe(int cual) {
        Fase[] todas = Fase.values();
        return cual >= 0 && cual < todas.length ? todas[cual] : Fase.TERMINO;
    }

    private static String tiempo(int seg) {
        return String.format("%02d:%02d", seg / 60, seg % 60);
    }
}
