package rebalia.mod.cliente.mercado;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import rebalia.mod.RebaliaMod;
import rebalia.mod.cliente.piezas.Campo;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.mercado.Dinero;
import rebalia.mod.mercado.RedDelMercado;
import rebalia.mod.mercado.RedDelMercado.Nota;

/**
 * Lo que comparten la tienda y el cajero. Aquí solo se dibuja y se pide: quien cobra y entrega es el servidor, y cada
 * que algo cambia manda la ventana otra vez.
 */
public abstract class VentanaDelMercado extends Screen {
    private static final ResourceLocation PANEL = ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, "dialogo/panel");
    static final int MARGEN = 8;
    /** Más dígitos que esto no caben en ninguna cuenta. */
    private static final int DIGITOS = 15;

    private final int anchoMaximo;
    private final int altoMaximo;
    private Nota nota = Nota.NINGUNA;
    /** Ya pidió algo y el servidor todavía no contesta. */
    private boolean esperando;
    int izquierda;
    int arriba;
    int ancho;
    int alto;

    VentanaDelMercado(String titulo, int anchoMaximo, int altoMaximo) {
        super(Component.literal(titulo));
        this.anchoMaximo = anchoMaximo;
        this.altoMaximo = altoMaximo;
    }

    /** El servidor dice que ya no se puede seguir: se alejó, o quien atendía se fue. */
    public static void terminar() {
        if (Minecraft.getInstance().screen instanceof VentanaDelMercado) {
            Minecraft.getInstance().setScreen(null);
        }
    }

    // ---- Pedir y recibir ----

    final void pedir(CustomPacketPayload pedido) {
        esperando = true;
        PacketDistributor.sendToServer(pedido);
        actualizar();
    }

    final void alRecibir(Nota nueva) {
        // Un aviso de que algo cambió no borra lo que se le contestó.
        if (esperando || nueva.dice()) {
            nota = nueva;
        }
        esperando = false;
        actualizar();
    }

    final boolean esperando() {
        return esperando;
    }

    /** Pone los botones de acuerdo con lo que hay y lo que está escrito. */
    abstract void actualizar();

    // ---- Acomodo ----

    @Override
    protected void init() {
        ancho = Math.min(width - 8, anchoMaximo);
        alto = Math.min(height - 8, altoMaximo);
        izquierda = (width - ancho) / 2;
        arriba = (height - alto) / 2;
    }

    final <T extends AbstractWidget> T poner(T pieza, int x, int y, int suAncho) {
        pieza.setPosition(x, y);
        pieza.setWidth(suAncho);
        return addRenderableWidget(pieza);
    }

    /** Un campo donde solo se pueden escribir números. */
    final Campo campoDeNumero(String texto, String pista) {
        var campo = new Campo(texto, pista, escrito -> { });
        campo.setMaxLength(DIGITOS);
        campo.setFilter(escrito -> escrito.chars().allMatch(letra -> letra >= '0' && letra <= '9'));
        campo.setResponder(escrito -> actualizar());
        return campo;
    }

    /** Lo escrito, o 0 si no hay nada. */
    static long numero(EditBox campo) {
        return campo.getValue().isEmpty() ? 0 : Long.parseLong(campo.getValue());
    }

    // ---- Ventana ----

    @Override
    public void onClose() {
        PacketDistributor.sendToServer(new RedDelMercado.Cerrar());
        super.onClose();
    }

    /** Lo que recibe el teclado si no se escogió otra cosa. */
    abstract AbstractWidget principal();

    @Override
    public boolean mouseClicked(double x, double y, int boton) {
        boolean hecho = super.mouseClicked(x, y, boton);
        if (!children().contains(getFocused())) {
            // Se tocó un botón que cambió la ventana, y ese botón ya no existe.
            setFocused(principal());
        }
        return hecho;
    }

    @Override
    public boolean keyPressed(int tecla, int codigo, int modificadores) {
        if (super.keyPressed(tecla, codigo, modificadores)) {
            return true;
        }
        if (tecla != GLFW.GLFW_KEY_ESCAPE && !(getFocused() instanceof EditBox)
                && minecraft.options.keyInventory.isActiveAndMatches(InputConstants.getKey(tecla, codigo))) {
            onClose();
            return true;
        }
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        dibujo.blitSprite(PANEL, izquierda, arriba, ancho, alto);
    }

    /** Hasta abajo de la ventana, en uno o más renglones. */
    final void dibujarNota(GuiGraphics dibujo) {
        List<FormattedCharSequence> renglones = font.split(nota.nota(), ancho - MARGEN * 2);
        int y = arriba + alto - 7 - renglones.size() * 9;
        for (FormattedCharSequence renglon : renglones) {
            dibujo.drawString(font, renglon, izquierda + MARGEN, y, nota.sePudo() ? Estilo.BIEN : Estilo.ERROR, false);
            y += 9;
        }
    }

    final void aLaDerecha(GuiGraphics dibujo, String texto, int x, int y, int color) {
        dibujo.drawString(font, texto, x - font.width(texto), y, color, false);
    }

    /** Una cantidad con su moneda, que termina en esa x. Devuelve dónde empieza. */
    final int dinero(GuiGraphics dibujo, long cantidad, int x, int y, int color) {
        String texto = Dinero.numero(cantidad);
        moneda(dibujo, x - 10, y - 1);
        aLaDerecha(dibujo, texto, x - 11, y, color);
        return x - 11 - font.width(texto);
    }

    /** La moneda más chica, del tamaño de una letra. */
    private static void moneda(GuiGraphics dibujo, int x, int y) {
        dibujo.pose().pushPose();
        dibujo.pose().translate(x, y, 0);
        dibujo.pose().scale(0.625f, 0.625f, 1);
        dibujo.renderFakeItem(Dinero.moneda(0).getDefaultInstance(), 0, 0);
        dibujo.pose().popPose();
    }

    @Override
    public Component getNarrationMessage() {
        return nota.dice() ? getTitle().copy().append(". ").append(nota.nota()) : getTitle();
    }
}
