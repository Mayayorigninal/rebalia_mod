package rebalia.mod.cliente.celular;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import rebalia.mod.celular.RedDelCelular;
import rebalia.mod.celular.RedDelCelular.Paso;

/** Marcar calles caminando, verlas en el mundo y deshacer trazos. */
final class AppDeCaminos extends PantallaDeApp {
    private static final int BOTON = 18;
    private static final int CAMPO = 18;

    private RedDelCelular.Trazo trazo = new RedDelCelular.Trazo(false, false, "", false);
    private String lugar = "";

    @Override
    protected void alAbrir() {
        pedir(RedDelCelular.Aplicacion.CAMINOS);
    }

    @Override
    protected void armar() {
        EditBox campo = agregar(new EditBox(letra, x + 10, y + 66, ancho - 20, CAMPO - 4, Component.literal("Lugar")));
        campo.setBordered(false);
        campo.setTextColor(Trazos.NEGRO);
        campo.setTextShadow(false);
        campo.setMaxLength(100);
        campo.setValue(lugar);
        campo.setHint(Component.literal("Lugar (opcional)"));
        campo.setResponder(texto -> lugar = texto);
    }

    @Override
    protected void recibir(CustomPacketPayload mensaje) {
        if (mensaje instanceof RedDelCelular.Trazo nuevo) {
            trazo = nuevo;
        }
    }

    // ---- Dibujo ----

    @Override
    protected void dibujar(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        Trazos.redondo(dibujo, x + 5, y + 4, x + ancho - 5, y + 54, 6, Trazos.BLANCO);
        int colorEstado = trazo.grabando() ? Trazos.VERDE : Trazos.GRIS;
        Trazos.circulo(dibujo, x + 14, y + 14, 4, colorEstado);
        dibujo.drawString(letra, trazo.grabando() ? "Grabando camino" : "Sin grabar", x + 23, y + 10, Trazos.NEGRO, false);
        dibujo.drawString(letra, trazo.viendo() ? "Caminos visibles en el mundo" : "Caminos ocultos",
                x + 10, y + 25, Trazos.GRIS, false);
        if (!trazo.dicho().isEmpty()) {
            dibujo.drawString(letra, Trazos.recortar(trazo.dicho(), ancho - 20), x + 10, y + 39,
                    trazo.esError() ? Trazos.ROJO : Trazos.AZUL, false);
        }

        Trazos.redondo(dibujo, x + 5, y + 62, x + ancho - 5, y + 62 + CAMPO, 6, Trazos.BLANCO);

        int cy = y + 88;
        if (!trazo.grabando()) {
            Trazos.boton(dibujo, x + 6, cy, ancho - 12, BOTON, "Grabar camino", Trazos.VERDE,
                    Trazos.dentro(ratonX, ratonY, x + 6, cy, ancho - 12, BOTON));
            cy += BOTON + 5;
        } else {
            Trazos.boton(dibujo, x + 6, cy, ancho - 12, BOTON, "Terminar y guardar", Trazos.AZUL,
                    Trazos.dentro(ratonX, ratonY, x + 6, cy, ancho - 12, BOTON));
            cy += BOTON + 5;
            Trazos.boton(dibujo, x + 6, cy, ancho - 12, BOTON, "Cancelar grabación", Trazos.ROJO,
                    Trazos.dentro(ratonX, ratonY, x + 6, cy, ancho - 12, BOTON));
            cy += BOTON + 5;
        }
        Trazos.boton(dibujo, x + 6, cy, ancho - 12, BOTON, "Deshacer último", Trazos.NARANJA,
                Trazos.dentro(ratonX, ratonY, x + 6, cy, ancho - 12, BOTON));
        cy += BOTON + 5;
        Trazos.boton(dibujo, x + 6, cy, ancho - 12, BOTON, trazo.viendo() ? "Ocultar caminos" : "Ver caminos",
                trazo.viendo() ? Trazos.GRIS : Trazos.MORADO,
                Trazos.dentro(ratonX, ratonY, x + 6, cy, ancho - 12, BOTON));
    }

    // ---- Entrada ----

    @Override
    protected boolean clic(double ratonX, double ratonY, int boton) {
        int cy = y + 88;
        if (!trazo.grabando()) {
            if (Trazos.dentro(ratonX, ratonY, x + 6, cy, ancho - 12, BOTON)) {
                mandar(new RedDelCelular.Trazar(Paso.GRABAR.ordinal(), lugar.strip()));
                celular.onClose();
                return true;
            }
            cy += BOTON + 5;
        } else {
            if (Trazos.dentro(ratonX, ratonY, x + 6, cy, ancho - 12, BOTON)) {
                mandar(new RedDelCelular.Trazar(Paso.TERMINAR.ordinal(), lugar.strip()));
                return true;
            }
            cy += BOTON + 5;
            if (Trazos.dentro(ratonX, ratonY, x + 6, cy, ancho - 12, BOTON)) {
                mandar(new RedDelCelular.Trazar(Paso.CANCELAR.ordinal(), ""));
                return true;
            }
            cy += BOTON + 5;
        }
        if (Trazos.dentro(ratonX, ratonY, x + 6, cy, ancho - 12, BOTON)) {
            mandar(new RedDelCelular.Trazar(Paso.DESHACER.ordinal(), ""));
            return true;
        }
        cy += BOTON + 5;
        if (Trazos.dentro(ratonX, ratonY, x + 6, cy, ancho - 12, BOTON)) {
            mandar(new RedDelCelular.Trazar((trazo.viendo() ? Paso.OCULTAR : Paso.VER).ordinal(), ""));
            return true;
        }
        return false;
    }
}
