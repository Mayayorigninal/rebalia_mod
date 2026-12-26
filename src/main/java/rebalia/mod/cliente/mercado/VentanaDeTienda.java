package rebalia.mod.cliente.mercado;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Campo;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.cliente.piezas.Retratos;
import rebalia.mod.mercado.Dinero;
import rebalia.mod.mercado.RedDelMercado;
import rebalia.mod.mercado.RedDelMercado.Oferta;
import rebalia.mod.mercado.RedDelMercado.VerTienda;

/** La tienda de un NPC: arriba quién es y cuánto traes, en medio lo que hay, y abajo cuántos quieres. */
public final class VentanaDeTienda extends VentanaDelMercado {
    private static final int LADO_DEL_RETRATO = 36;
    /** Lo que ocupan la cantidad, los botones y la nota. */
    private static final int PIE = 40;

    private final Retratos retratos = new Retratos();
    private VerTienda tienda;
    /** Si se ve lo que la tienda vende, o lo que compra. */
    private boolean comprando;
    private ListaDeOfertas lista;
    private Campo cantidad;
    private Boton menos;
    private Boton mas;
    private Boton todos;
    private Boton hacer;

    private VentanaDeTienda(VerTienda tienda) {
        super(tienda.nombre(), 320, 224);
        this.tienda = tienda;
        this.comprando = hay(true);
    }

    public static void mostrar(VerTienda mensaje) {
        Minecraft juego = Minecraft.getInstance();
        if (juego.screen instanceof VentanaDeTienda ventana && !mensaje.abre()) {
            ventana.tienda = mensaje;
            ventana.alRecibir(mensaje.nota());
        } else if (mensaje.abre()) {
            juego.setScreen(new VentanaDeTienda(mensaje));
        }
    }

    private boolean hay(boolean seVende) {
        return tienda.ofertas().stream().anyMatch(una -> una.seVende() == seVende);
    }

    // ---- Acomodo ----

    @Override
    protected void init() {
        super.init();
        int x = izquierda + MARGEN;
        int adentro = ancho - MARGEN * 2;
        int y = arriba + MARGEN + LADO_DEL_RETRATO + 4;
        if (hay(true) && hay(false)) {
            int mitad = (adentro - Estilo.ESPACIO) / 2;
            poner(new Boton("Comprar", () -> cambiar(true)).encendido(comprando), x, y, mitad);
            poner(new Boton("Vender", () -> cambiar(false)).encendido(!comprando), x + mitad + Estilo.ESPACIO, y, adentro - mitad - Estilo.ESPACIO);
            y += Estilo.ALTO + 4;
        }
        lista = poner(new ListaDeOfertas(this, this::alEscoger), x + 1, y, adentro - 2);
        lista.setHeight(arriba + alto - PIE - y);
        int abajo = arriba + alto - PIE + 5;
        menos = poner(new Boton("−", () -> sumar(-paso())).ayuda("Con Mayús, de diez en diez"), x, abajo, Estilo.ALTO);
        cantidad = poner(campoDeNumero("1", ""), x + 18, abajo, 34);
        cantidad.setMaxLength(3);
        mas = poner(new Boton("+", () -> sumar(paso())).ayuda("Con Mayús, de diez en diez"), x + 55, abajo, Estilo.ALTO);
        todos = poner(new Boton("Máx.", this::ponerTodos).ayuda("Lo más que puedes ahora"), x + 73, abajo, 32);
        hacer = poner(new Boton("", this::hacer).color(Estilo.DORADO), x + 108, abajo, adentro - 108);
        setInitialFocus(principal());
        actualizar();
    }

    private void cambiar(boolean aComprar) {
        comprando = aComprar;
        rebuildWidgets();
    }

    private void alEscoger() {
        cantidad.setValue("1");
        actualizar();
    }

    // ---- Cuántos ----

    private static int paso() {
        return hasShiftDown() ? 10 : 1;
    }

    private void sumar(int cuantos) {
        long ahora = numero(cantidad);
        // De 1 a 10, no a 11.
        long nuevo = ahora == 1 && cuantos == 10 ? 10 : ahora + cuantos;
        Oferta oferta = lista.escogida();
        cantidad.setValue(Long.toString(Math.clamp(nuevo, 1, oferta == null ? 1 : Math.max(1, oferta.puede()))));
    }

    private void ponerTodos() {
        Oferta oferta = lista.escogida();
        cantidad.setValue(Integer.toString(oferta == null ? 1 : Math.max(1, oferta.puede())));
    }

    private void hacer() {
        Oferta oferta = lista.escogida();
        if (oferta != null && numero(cantidad) > 0 && !esperando()) {
            pedir(new RedDelMercado.Tratar(oferta.clave(), (int) numero(cantidad), oferta.precio()));
        }
    }

    @Override
    void actualizar() {
        if (hacer == null) {
            return;
        }
        lista.llenar(tienda.ofertas().stream().filter(una -> una.seVende() == comprando).toList());
        Oferta oferta = lista.escogida();
        long veces = numero(cantidad);
        String verbo = comprando ? "Comprar" : "Vender";
        hacer.setMessage(Component.literal(oferta == null || veces == 0 ? verbo
                : verbo + " " + Dinero.numero(veces * oferta.cantidad()) + " por " + Dinero.texto(veces * oferta.precio())));
        hacer.activo(oferta != null && veces > 0 && veces <= oferta.puede() && !esperando());
        menos.activo(veces > 1);
        mas.activo(oferta != null && veces < oferta.puede());
        todos.activo(oferta != null && oferta.puede() > 0);
    }

    // ---- Ventana ----

    @Override
    AbstractWidget principal() {
        return lista;
    }

    @Override
    public void tick() {
        retratos.tick();
    }

    @Override
    public boolean keyPressed(int tecla, int codigo, int modificadores) {
        boolean aceptar = tecla == GLFW.GLFW_KEY_ENTER || tecla == GLFW.GLFW_KEY_KP_ENTER;
        if (aceptar && !(getFocused() instanceof Boton)) {
            if (hacer.active) {
                hacer.onPress();
            }
            return true;
        }
        return super.keyPressed(tecla, codigo, modificadores);
    }

    @Override
    public void renderBackground(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        super.renderBackground(dibujo, ratonX, ratonY, parcial);
        int x = izquierda + MARGEN;
        int y = arriba + MARGEN;
        if (tienda.apariencia().isPresent()) {
            retratos.dibujar(dibujo, tienda.apariencia().get(), x, y, LADO_DEL_RETRATO);
            x += LADO_DEL_RETRATO + 6;
        }
        int derecha = izquierda + ancho - MARGEN;
        int encima = dinero(dibujo, tienda.encima(), derecha, y + 2, Estilo.TEXTO) - 4;
        aLaDerecha(dibujo, "Llevas", encima, y + 2, Estilo.TENUE);
        int cuenta = dinero(dibujo, tienda.saldo(), derecha, y + 14, Estilo.TEXTO) - 4;
        aLaDerecha(dibujo, "En tu cuenta", cuenta, y + 14, Estilo.TENUE);
        int libre = Math.min(encima - font.width("Llevas"), cuenta - font.width("En tu cuenta")) - x - 6;
        dibujo.drawString(font, Estilo.recortar(font, tienda.nombre(), libre), x, y + 2, Estilo.DORADO, false);
        if (!tienda.quien().equals(tienda.nombre())) {
            dibujo.drawString(font, Estilo.recortar(font, tienda.quien(), libre), x, y + 14, Estilo.TENUE, false);
        }
        if (!comprando && tienda.porPagarle() >= 0) {
            String tope = tienda.porPagarle() == 0 ? "Hoy ya no te puede pagar más" : "Hoy te puede pagar hasta " + Dinero.texto(tienda.porPagarle());
            aLaDerecha(dibujo, tope, derecha, y + 27, tienda.porPagarle() == 0 ? Estilo.ERROR : Estilo.TENUE);
        }
        dibujarNota(dibujo);
    }
}
