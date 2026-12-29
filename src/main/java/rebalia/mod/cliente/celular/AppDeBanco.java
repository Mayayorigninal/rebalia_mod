package rebalia.mod.cliente.celular;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import rebalia.mod.celular.RedDelCelular;
import rebalia.mod.social.RedDeMensajes;

/** Banco del celular: muestra el saldo y permite transferir dinero a otro jugador. */
final class AppDeBanco extends PantallaDeApp {
    private static final int BOTON = 18;
    private static final int CAMPO = 18;

    private final Lista<RedDeMensajes.Contacto> lista = new Lista<>(26, this::unContacto);
    private RedDelCelular.Banco estado;
    private boolean eligiendo;
    private String para = "";
    private String cantidad = "";
    private String avisoLocal = "";

    @Override
    protected void alAbrir() {
        mandar(new RedDelCelular.PedirBanco());
        mandar(new RedDeMensajes.PedirContactos());
    }

    @Override
    protected void armar() {
        lista.poner(x, y + 4, ancho, alto - 8);
        if (!eligiendo) {
            EditBox campo = agregar(new EditBox(letra, x + 14, y + 149, ancho - 28, CAMPO - 6, Component.literal("Cantidad")));
            campo.setBordered(false);
            campo.setTextColor(Trazos.texto());
            campo.setTextShadow(false);
            campo.setMaxLength(12);
            campo.setValue(cantidad);
            campo.setHint(Component.literal("Cantidad"));
            campo.setResponder(texto -> {
                String limpio = texto.replaceAll("[^0-9]", "");
                cantidad = limpio;
                if (!limpio.equals(texto)) {
                    campo.setValue(limpio);
                }
                avisoLocal = "";
            });
        }
    }

    @Override
    protected void recibir(CustomPacketPayload mensaje) {
        if (mensaje instanceof RedDelCelular.Banco nuevo) {
            estado = nuevo;
            avisoLocal = "";
        } else if (mensaje instanceof RedDeMensajes.Contactos nuevos) {
            lista.con(nuevos.todos());
        }
    }

    @Override
    protected boolean regresar() {
        if (eligiendo) {
            eligiendo = false;
            celular.rehacer();
            return true;
        }
        return false;
    }

    @Override
    protected String titulo() {
        return eligiendo ? "Elegir destinatario" : "Banco";
    }

    @Override
    protected void dibujar(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        if (eligiendo) {
            lista.dibujar(this, dibujo, ratonX, ratonY);
            return;
        }
        Trazos.redondo(dibujo, x + 5, y + 4, x + ancho - 5, y + 66, 6, Trazos.tarjeta());
        dibujo.drawString(letra, "En tu cuenta", x + 12, y + 11, Trazos.secundario(), false);
        dibujo.drawString(letra, estado == null ? "..." : Trazos.recortar(estado.enLaCuenta(), ancho - 24),
                x + 12, y + 25, Trazos.AZUL, false);
        dibujo.drawString(letra, estado == null ? "" : Trazos.recortar("Encima: " + estado.encima(), ancho - 24),
                x + 12, y + 42, Trazos.texto(), false);

        Trazos.redondo(dibujo, x + 5, y + 74, x + ancho - 5, y + 196, 6, Trazos.tarjeta());
        dibujo.drawString(letra, "Enviar dinero", x + 12, y + 81, Trazos.texto(), false);
        dibujo.drawString(letra, "Para:", x + 12, y + 96, Trazos.secundario(), false);
        Trazos.boton(dibujo, x + 10, y + 108, ancho - 20, BOTON,
                para.isEmpty() ? "Elegir jugador" : para,
                para.isEmpty() ? Trazos.secundario() : Trazos.MORADO,
                Trazos.dentro(ratonX, ratonY, x + 10, y + 108, ancho - 20, BOTON));

        dibujo.drawString(letra, "Cantidad:", x + 12, y + 132, Trazos.secundario(), false);
        Trazos.redondo(dibujo, x + 10, y + 144, x + ancho - 10, y + 144 + CAMPO, 5, Trazos.raya());
        Trazos.redondo(dibujo, x + 11, y + 145, x + ancho - 11, y + 143 + CAMPO, 4, Trazos.fondo());

        Trazos.boton(dibujo, x + 10, y + 170, ancho - 20, BOTON, "Enviar", Trazos.VERDE,
                Trazos.dentro(ratonX, ratonY, x + 10, y + 170, ancho - 20, BOTON));

        String msg = !avisoLocal.isEmpty() ? avisoLocal : estado == null ? "" : estado.dicho();
        if (!msg.isEmpty()) {
            int color = !avisoLocal.isEmpty() || (estado != null && estado.esError()) ? Trazos.ROJO : Trazos.VERDE;
            Trazos.parrafo(dibujo, msg, x + 8, y + 204, ancho - 16, color);
        }
    }

    private void unContacto(GuiGraphics dibujo, RedDeMensajes.Contacto cual, int rx, int ry, int rancho) {
        Trazos.circulo(dibujo, rx + 10, ry + 13, 3, cual.conectado() ? Trazos.VERDE : Trazos.secundario());
        dibujo.drawString(letra, Trazos.recortar(cual.nombre(), rancho - 24), rx + 18, ry + 9, Trazos.texto(), false);
    }

    @Override
    protected boolean clic(double ratonX, double ratonY, int boton) {
        if (eligiendo) {
            RedDeMensajes.Contacto c = lista.en(ratonX, ratonY);
            if (c != null) {
                para = c.nombre();
                eligiendo = false;
                avisoLocal = "";
                celular.rehacer();
                return true;
            }
            return false;
        }
        if (Trazos.dentro(ratonX, ratonY, x + 10, y + 108, ancho - 20, BOTON)) {
            eligiendo = true;
            mandar(new RedDeMensajes.PedirContactos());
            celular.rehacer();
            return true;
        }
        if (Trazos.dentro(ratonX, ratonY, x + 10, y + 170, ancho - 20, BOTON)) {
            if (para.isEmpty()) {
                avisoLocal = "Elige a quién enviar dinero.";
                return true;
            }
            long cuanto;
            try {
                cuanto = Long.parseLong(cantidad);
            } catch (NumberFormatException ignored) {
                cuanto = 0;
            }
            if (cuanto <= 0) {
                avisoLocal = "Escribe una cantidad mayor que 0.";
                return true;
            }
            avisoLocal = "";
            mandar(new RedDelCelular.MandarDinero(para, cuanto));
            cantidad = "";
            celular.rehacer();
            return true;
        }
        return false;
    }

    @Override
    protected boolean rueda(double ratonX, double ratonY, double cuanto) {
        return eligiendo && lista.rueda(cuanto);
    }
}
