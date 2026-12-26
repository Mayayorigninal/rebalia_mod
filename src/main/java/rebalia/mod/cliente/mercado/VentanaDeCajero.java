package rebalia.mod.cliente.mercado;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Campo;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.dinero.Monedas;
import rebalia.mod.mercado.Dinero;
import rebalia.mod.mercado.RedDelMercado;
import rebalia.mod.mercado.RedDelMercado.Orden;
import rebalia.mod.mercado.RedDelMercado.VerCajero;

/** El cajero: guardar y sacar monedas, cambiarlas por más chicas o más grandes, y mandarle a alguien. */
public final class VentanaDeCajero extends VentanaDelMercado {
    private static final int LARGO_DE_UN_NOMBRE = 16;

    private VerCajero cajero;
    private Campo cuanto;
    private Campo paraQuien;
    private Boton depositar;
    private Boton depositarTodo;
    private Boton retirar;
    private Boton juntar;
    private Boton mandar;
    private final List<Boton> partir = new ArrayList<>();
    /** Ya tocó «Mandar» una vez: el dinero que se manda no regresa, así que se pregunta. */
    private boolean seguro;

    private VentanaDeCajero(VerCajero cajero) {
        super("Cajero", 280, 166);
        this.cajero = cajero;
    }

    public static void mostrar(VerCajero mensaje) {
        Minecraft juego = Minecraft.getInstance();
        if (juego.screen instanceof VentanaDeCajero ventana && !mensaje.abre()) {
            ventana.cajero = mensaje;
            ventana.alRecibir(mensaje.nota());
        } else if (mensaje.abre()) {
            juego.setScreen(new VentanaDeCajero(mensaje));
        }
    }

    // ---- Acomodo ----

    private int anchoDeUna() {
        return (ancho - MARGEN * 2 - Estilo.ESPACIO * (Monedas.TIERS - 1)) / Monedas.TIERS;
    }

    private int xDeUna(int tier) {
        return izquierda + MARGEN + tier * (anchoDeUna() + Estilo.ESPACIO);
    }

    @Override
    protected void init() {
        super.init();
        int x = izquierda + MARGEN;
        int adentro = ancho - MARGEN * 2;
        int y = arriba + 58;
        juntar = poner(new Boton("Juntar", () -> pedir(Orden.JUNTAR, 0))
                .ayuda("Cambia lo que llevas por las monedas más grandes que se pueda"), xDeUna(0), y, anchoDeUna());
        partir.clear();
        for (int i = 1; i < Monedas.TIERS; i++) {
            int tier = i;
            long cuantas = Dinero.monedas().valor(i) / Dinero.monedas().valor(i - 1);
            partir.add(poner(new Boton("Partir", () -> pedir(Orden.PARTIR, tier))
                    .ayuda("Cambia una por " + cuantas + " de las de tier " + i), xDeUna(i), y, anchoDeUna()));
        }
        y += 28;
        cuanto = poner(campoDeNumero(cuanto == null ? "" : cuanto.getValue(), "¿Cuánto?"), x, y, 72);
        int tercio = (adentro - 72 - Estilo.ESPACIO * 3) / 3;
        depositar = poner(new Boton("Depositar", () -> pedir(Orden.DEPOSITAR, numero(cuanto)))
                .ayuda("De lo que llevas a tu cuenta"), x + 75, y, tercio);
        depositarTodo = poner(new Boton("Todo", () -> pedir(Orden.DEPOSITAR, cajero.encima()))
                .ayuda("Deposita en tu cuenta todas las monedas que llevas"), x + 78 + tercio, y, tercio);
        retirar = poner(new Boton("Retirar", () -> pedir(Orden.RETIRAR, numero(cuanto)))
                .ayuda("De tu cuenta a tu inventario"), x + 81 + tercio * 2, y, tercio);
        y += Estilo.ALTO + 14;
        String antes = paraQuien == null ? "" : paraQuien.getValue();
        paraQuien = poner(new Campo(antes, "¿A quién?", escrito -> alCambiarElNombre()), x, y, 110);
        paraQuien.setMaxLength(LARGO_DE_UN_NOMBRE);
        paraQuien.ayuda("Con Tab se completa el nombre. Le llega aunque no esté conectado");
        mandar = poner(new Boton("Mandar", this::mandar).color(Estilo.DORADO), x + 113, y, adentro - 113);
        setInitialFocus(principal());
        actualizar();
    }

    // ---- Pedir ----

    private void pedir(Orden orden, long cantidad) {
        if (!esperando()) {
            seguro = false;
            pedir(new RedDelMercado.UsarCajero(orden.ordinal(), cantidad, orden == Orden.MANDAR ? paraQuien.getValue().strip() : ""));
        }
    }

    private void mandar() {
        if (seguro) {
            pedir(Orden.MANDAR, numero(cuanto));
        } else {
            seguro = true;
            // Solo por aquí se llega con «seguro»: cambiar la cantidad o el nombre lo quita.
            ponerMandar();
        }
    }

    private void alCambiarElNombre() {
        String completo = completo();
        paraQuien.setSuggestion(completo == null ? null : completo.substring(paraQuien.getValue().length()));
        actualizar();
    }

    /** El primer jugador que empieza con lo escrito, o null. */
    private String completo() {
        String escrito = paraQuien.getValue();
        return escrito.isEmpty() ? null : cajero.conocidos().stream()
                .filter(nombre -> nombre.regionMatches(true, 0, escrito, 0, escrito.length())).findFirst().orElse(null);
    }

    @Override
    void actualizar() {
        if (mandar == null) {
            return;
        }
        boolean listo = !esperando();
        long cantidad = numero(cuanto);
        depositar.activo(listo && cantidad > 0 && cantidad <= cajero.encima());
        depositarTodo.activo(listo && cajero.encima() > 0);
        retirar.activo(listo && cantidad > 0 && cantidad <= cajero.saldo());
        juntar.activo(listo && cajero.encima() > 0);
        for (int i = 0; i < partir.size(); i++) {
            partir.get(i).activo(listo && cajero.monedas().get(i + 1) > 0);
        }
        seguro = false;
        ponerMandar();
    }

    private void ponerMandar() {
        long cantidad = numero(cuanto);
        boolean sePuede = !esperando() && cantidad > 0 && cantidad <= cajero.saldo() && !paraQuien.getValue().isBlank();
        mandar.activo(sePuede);
        mandar.encendido(seguro);
        mandar.setMessage(Component.literal(seguro ? "¿Seguro? Toca otra vez"
                : sePuede ? "Mandar " + Dinero.numero(cantidad) + " de tu cuenta" : "Mandar de tu cuenta"));
    }

    // ---- Ventana ----

    @Override
    AbstractWidget principal() {
        return cuanto;
    }

    @Override
    public boolean keyPressed(int tecla, int codigo, int modificadores) {
        if (tecla == GLFW.GLFW_KEY_TAB && getFocused() == paraQuien && completo() != null
                && !completo().equals(paraQuien.getValue())) {
            paraQuien.setValue(completo());
            return true;
        }
        return super.keyPressed(tecla, codigo, modificadores);
    }

    @Override
    public void renderBackground(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        super.renderBackground(dibujo, ratonX, ratonY, parcial);
        int x = izquierda + MARGEN;
        int y = arriba + MARGEN + 1;
        dibujo.drawString(font, "En tu cuenta", x, y, Estilo.TENUE, false);
        dibujo.drawString(font, Dinero.texto(cajero.saldo()), x, y + 11, Estilo.DORADO, false);
        aLaDerecha(dibujo, "Llevas encima", izquierda + ancho - MARGEN, y, Estilo.TENUE);
        aLaDerecha(dibujo, Dinero.texto(cajero.encima()), izquierda + ancho - MARGEN, y + 11, Estilo.TEXTO);
        for (int i = 0; i < Monedas.TIERS; i++) {
            Estilo.caja(dibujo, xDeUna(i), y + 26, anchoDeUna(), 20, Estilo.FONDO_DE_CAMPO, Estilo.BORDE);
            dibujo.renderFakeItem(Dinero.moneda(i).getDefaultInstance(), xDeUna(i) + 3, y + 28);
            aLaDerecha(dibujo, "×" + Dinero.numero(cajero.monedas().get(i)), xDeUna(i) + anchoDeUna() - 5, y + 32,
                    cajero.monedas().get(i) > 0 ? Estilo.TEXTO : Estilo.APAGADO);
        }
        dibujo.drawString(font, "Depositar y retirar", x, arriba + 76, Estilo.TENUE, false);
        dibujo.drawString(font, "Mandarle a alguien esa cantidad", x, arriba + 105, Estilo.TENUE, false);
        dibujarNota(dibujo);
    }

    @Override
    public void render(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        super.render(dibujo, ratonX, ratonY, parcial);
        for (int i = 0; i < Monedas.TIERS; i++) {
            if (ratonX >= xDeUna(i) && ratonX < xDeUna(i) + anchoDeUna() && ratonY >= arriba + 35 && ratonY < arriba + 55) {
                dibujo.renderTooltip(font, Dinero.moneda(i).getDefaultInstance(), ratonX, ratonY);
            }
        }
    }
}
