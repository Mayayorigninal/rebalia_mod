package rebalia.mod.cliente.celular;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import rebalia.mod.cliente.AjustesDelCliente;

/** Configuración local del celular: modo estándar/edición, tema claro/oscuro, tonos, volumen y calidad de video. */
final class AppDeAjustes extends PantallaDeApp {
    private static final int BOTON = 16;
    private static final int PASO = 44;

    private double bajado;

    private int totalContenido() {
        int tarjetas = Aplicaciones.puedeEditar() ? 6 : 5;
        return 4 + tarjetas * PASO;
    }

    @Override
    protected void dibujar(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        recortar(dibujo, x, y, x + ancho, y + alto);
        int cy = y + 4 - (int) bajado;
        if (Aplicaciones.puedeEditar()) {
            boolean ed = Aplicaciones.enEdicion();
            tarjeta(dibujo, cy, 38);
            dibujo.drawString(letra, "Modo del celular", x + 10, cy + 5, Trazos.texto(), false);
            int half = (ancho - 24) / 2;
            Trazos.boton(dibujo, x + 10, cy + 17, half, BOTON, "Estándar", ed ? Trazos.secundario() : Trazos.AZUL,
                    Trazos.dentro(ratonX, ratonY, x + 10, cy + 17, half, BOTON));
            Trazos.boton(dibujo, x + 14 + half, cy + 17, half, BOTON, "Edición", ed ? Trazos.NARANJA : Trazos.secundario(),
                    Trazos.dentro(ratonX, ratonY, x + 14 + half, cy + 17, half, BOTON));
            cy += PASO;
        }

        boolean osc = Trazos.oscuro();
        tarjeta(dibujo, cy, 38);
        dibujo.drawString(letra, "Tema", x + 10, cy + 5, Trazos.texto(), false);
        int half = (ancho - 24) / 2;
        Trazos.boton(dibujo, x + 10, cy + 17, half, BOTON, "Claro", osc ? Trazos.secundario() : Trazos.AZUL,
                Trazos.dentro(ratonX, ratonY, x + 10, cy + 17, half, BOTON));
        Trazos.boton(dibujo, x + 14 + half, cy + 17, half, BOTON, "Oscuro", osc ? Trazos.MORADO : Trazos.secundario(),
                Trazos.dentro(ratonX, ratonY, x + 14 + half, cy + 17, half, BOTON));
        cy += PASO;

        int tl = AjustesDelCliente.CELULAR_TONO_LLAMADA.get();
        tarjeta(dibujo, cy, 38);
        dibujo.drawString(letra, "Tono de llamada", x + 10, cy + 5, Trazos.texto(), false);
        int wTono = ancho - 44;
        Trazos.boton(dibujo, x + 10, cy + 17, wTono, BOTON, Tonos.LLAMADAS[Math.clamp(tl, 0, Tonos.LLAMADAS.length - 1)],
                Trazos.AZUL, Trazos.dentro(ratonX, ratonY, x + 10, cy + 17, wTono, BOTON));
        Trazos.boton(dibujo, x + 14 + wTono, cy + 17, 20, BOTON, "▶", Trazos.VERDE,
                Trazos.dentro(ratonX, ratonY, x + 14 + wTono, cy + 17, 20, BOTON));
        cy += PASO;

        int tm = AjustesDelCliente.CELULAR_TONO_MENSAJE.get();
        tarjeta(dibujo, cy, 38);
        dibujo.drawString(letra, "Tono de mensaje", x + 10, cy + 5, Trazos.texto(), false);
        Trazos.boton(dibujo, x + 10, cy + 17, wTono, BOTON, Tonos.MENSAJES[Math.clamp(tm, 0, Tonos.MENSAJES.length - 1)],
                Trazos.AZUL, Trazos.dentro(ratonX, ratonY, x + 10, cy + 17, wTono, BOTON));
        Trazos.boton(dibujo, x + 14 + wTono, cy + 17, 20, BOTON, "▶", Trazos.VERDE,
                Trazos.dentro(ratonX, ratonY, x + 14 + wTono, cy + 17, 20, BOTON));
        cy += PASO;

        int vol = AjustesDelCliente.CELULAR_VOLUMEN.get();
        tarjeta(dibujo, cy, 38);
        dibujo.drawString(letra, "Volumen: " + vol + "%", x + 10, cy + 5, Trazos.texto(), false);
        Trazos.boton(dibujo, x + 10, cy + 17, 24, BOTON, "-", Trazos.secundario(),
                Trazos.dentro(ratonX, ratonY, x + 10, cy + 17, 24, BOTON));
        int bx = x + 38;
        int bw = ancho - 76;
        Trazos.redondo(dibujo, bx, cy + 23, bx + bw, cy + 27, 2, Trazos.raya());
        if (vol > 0) {
            Trazos.redondo(dibujo, bx, cy + 23, bx + bw * vol / 100, cy + 27, 2, Trazos.VERDE);
        }
        Trazos.boton(dibujo, x + ancho - 34, cy + 17, 24, BOTON, "+", Trazos.secundario(),
                Trazos.dentro(ratonX, ratonY, x + ancho - 34, cy + 17, 24, BOTON));
        cy += PASO;

        boolean alta = AjustesDelCliente.CELULAR_VIDEO_ALTO.get();
        tarjeta(dibujo, cy, 38);
        dibujo.drawString(letra, "Video real", x + 10, cy + 5, Trazos.texto(), false);
        Trazos.boton(dibujo, x + 10, cy + 17, half, BOTON, "128×256", alta ? Trazos.secundario() : Trazos.AZUL,
                Trazos.dentro(ratonX, ratonY, x + 10, cy + 17, half, BOTON));
        Trazos.boton(dibujo, x + 14 + half, cy + 17, half, BOTON, "240×480", alta ? Trazos.MORADO : Trazos.secundario(),
                Trazos.dentro(ratonX, ratonY, x + 14 + half, cy + 17, half, BOTON));
        soltarRecorte(dibujo);
    }

    private void tarjeta(GuiGraphics dibujo, int top, int h) {
        Trazos.redondo(dibujo, x + 5, top, x + ancho - 5, top + h, 6, Trazos.tarjeta());
    }

    @Override
    protected boolean clic(double ratonX, double ratonY, int boton) {
        int cy = y + 4 - (int) bajado;
        int half = (ancho - 24) / 2;
        if (Aplicaciones.puedeEditar()) {
            if (Trazos.dentro(ratonX, ratonY, x + 10, cy + 17, half, BOTON)) {
                AjustesDelCliente.CELULAR_EDICION.set(false);
                return true;
            }
            if (Trazos.dentro(ratonX, ratonY, x + 14 + half, cy + 17, half, BOTON)) {
                AjustesDelCliente.CELULAR_EDICION.set(true);
                return true;
            }
            cy += PASO;
        }
        if (Trazos.dentro(ratonX, ratonY, x + 10, cy + 17, half, BOTON)) {
            AjustesDelCliente.CELULAR_OSCURO.set(false);
            return true;
        }
        if (Trazos.dentro(ratonX, ratonY, x + 14 + half, cy + 17, half, BOTON)) {
            AjustesDelCliente.CELULAR_OSCURO.set(true);
            return true;
        }
        cy += PASO;

        int wTono = ancho - 44;
        if (Trazos.dentro(ratonX, ratonY, x + 10, cy + 17, wTono, BOTON)) {
            int sig = (AjustesDelCliente.CELULAR_TONO_LLAMADA.get() + 1) % Tonos.LLAMADAS.length;
            AjustesDelCliente.CELULAR_TONO_LLAMADA.set(sig);
            Tonos.probarLlamada(sig);
            return true;
        }
        if (Trazos.dentro(ratonX, ratonY, x + 14 + wTono, cy + 17, 20, BOTON)) {
            Tonos.probarLlamada(AjustesDelCliente.CELULAR_TONO_LLAMADA.get());
            return true;
        }
        cy += PASO;

        if (Trazos.dentro(ratonX, ratonY, x + 10, cy + 17, wTono, BOTON)) {
            int sig = (AjustesDelCliente.CELULAR_TONO_MENSAJE.get() + 1) % Tonos.MENSAJES.length;
            AjustesDelCliente.CELULAR_TONO_MENSAJE.set(sig);
            Tonos.probarMensaje(sig);
            return true;
        }
        if (Trazos.dentro(ratonX, ratonY, x + 14 + wTono, cy + 17, 20, BOTON)) {
            Tonos.probarMensaje(AjustesDelCliente.CELULAR_TONO_MENSAJE.get());
            return true;
        }
        cy += PASO;

        if (Trazos.dentro(ratonX, ratonY, x + 10, cy + 17, 24, BOTON)) {
            int v = Math.max(0, AjustesDelCliente.CELULAR_VOLUMEN.get() - 10);
            AjustesDelCliente.CELULAR_VOLUMEN.set(v);
            if (v > 0) {
                Tonos.probarMensaje(AjustesDelCliente.CELULAR_TONO_MENSAJE.get());
            }
            return true;
        }
        if (Trazos.dentro(ratonX, ratonY, x + ancho - 34, cy + 17, 24, BOTON)) {
            int v = Math.min(100, AjustesDelCliente.CELULAR_VOLUMEN.get() + 10);
            AjustesDelCliente.CELULAR_VOLUMEN.set(v);
            Tonos.probarMensaje(AjustesDelCliente.CELULAR_TONO_MENSAJE.get());
            return true;
        }
        cy += PASO;

        if (Trazos.dentro(ratonX, ratonY, x + 10, cy + 17, half, BOTON)) {
            AjustesDelCliente.CELULAR_VIDEO_ALTO.set(false);
            return true;
        }
        if (Trazos.dentro(ratonX, ratonY, x + 14 + half, cy + 17, half, BOTON)) {
            AjustesDelCliente.CELULAR_VIDEO_ALTO.set(true);
            return true;
        }
        return false;
    }

    @Override
    protected boolean rueda(double ratonX, double ratonY, double cuanto) {
        int max = Math.max(0, totalContenido() - alto);
        if (max == 0) {
            return false;
        }
        bajado = Mth.clamp(bajado - cuanto * 18, 0, max);
        return true;
    }
}
