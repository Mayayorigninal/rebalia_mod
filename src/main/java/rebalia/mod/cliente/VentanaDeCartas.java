package rebalia.mod.cliente;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import rebalia.mod.RebaliaMod;
import rebalia.mod.charla.RedDeCartas;
import rebalia.mod.charla.RedDeCartas.Vista;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Estilo;

/** Las cartas que llegaron: a la izquierda la lista y a la derecha la que se está leyendo. */
public final class VentanaDeCartas extends Screen {
    private static final ResourceLocation PANEL = ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, "dialogo/panel");
    private static final int MARGEN = 8;
    private static final int RENGLON = 24;
    private static final int LETRA = 10;
    /** El papel, y la tinta con que se lee encima. */
    private static final int PAPEL = 0xff_e9dcc0;
    private static final int TINTA = 0xff_3a2c1d;
    private static final int TINTA_TENUE = 0xff_7d6a50;

    private List<Vista> cartas;
    private String nota;
    private int escogida = -1;
    private double corridaLaLista;
    private double corridoElTexto;
    private List<FormattedCharSequence> renglones = List.of();
    private Boton tirar;
    private int izquierda;
    private int arriba;
    private int ancho;
    private int alto;
    private int anchoDeLaLista;

    private VentanaDeCartas(RedDeCartas.Mostrar mensaje) {
        super(Component.literal("Cartas"));
        this.cartas = mensaje.cartas();
        this.nota = mensaje.nota();
    }

    public static void mostrar(RedDeCartas.Mostrar mensaje) {
        Minecraft juego = Minecraft.getInstance();
        if (mensaje.abre()) {
            juego.setScreen(new VentanaDeCartas(mensaje));
        } else if (juego.screen instanceof VentanaDeCartas ventana) {
            ventana.cartas = mensaje.cartas();
            ventana.nota = mensaje.nota();
            ventana.actualizar();
        }
    }

    // ---- Acomodo ----

    @Override
    protected void init() {
        ancho = Math.min(width - 8, 360);
        alto = Math.min(height - 8, 210);
        izquierda = (width - ancho) / 2;
        arriba = (height - alto) / 2;
        anchoDeLaLista = ancho * 2 / 5;
        int y = arriba + alto - MARGEN - Estilo.ALTO;
        var cerrar = Boton.justo("Cerrar", this::onClose);
        cerrar.setPosition(izquierda + ancho - MARGEN - cerrar.getWidth(), y);
        tirar = Boton.justo("Tirar", () -> PacketDistributor.sendToServer(new RedDeCartas.Tocar(escogida, true)));
        tirar.setPosition(cerrar.getX() - Estilo.ESPACIO - tirar.getWidth(), y);
        addRenderableWidget(cerrar);
        addRenderableWidget(tirar);
        actualizar();
    }

    private Vista escogida() {
        return cartas.stream().filter(una -> una.numero() == escogida).findFirst().orElse(null);
    }

    private void actualizar() {
        Vista vista = escogida();
        renglones = vista == null || vista.texto().isEmpty() ? List.of() : font.split(vista.texto().get(), anchoDelPapel() - 16);
        tirar.activo(vista != null && vista.texto().isPresent());
        corridaLaLista = Math.clamp(corridaLaLista, 0, sobraEnLaLista());
        corridoElTexto = Math.clamp(corridoElTexto, 0, sobraEnElTexto());
    }

    private void escoger(Vista vista) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1));
        escogida = vista.numero();
        corridoElTexto = 0;
        nota = "";
        if (vista.texto().isEmpty()) {
            PacketDistributor.sendToServer(new RedDeCartas.Tocar(escogida, false));
        }
        actualizar();
    }

    private int xDelPapel() {
        return izquierda + MARGEN + anchoDeLaLista + 6;
    }

    private int anchoDelPapel() {
        return izquierda + ancho - MARGEN - xDelPapel();
    }

    private int yDeAdentro() {
        return arriba + MARGEN + 12;
    }

    private int altoDeAdentro() {
        return alto - MARGEN * 2 - 12 - Estilo.ALTO - 5;
    }

    /** Lo que se ve del texto, sin el asunto ni quién la manda. */
    private int altoDelTexto() {
        return altoDeAdentro() - 36;
    }

    private int sobraEnLaLista() {
        return Math.max(0, cartas.size() * RENGLON - altoDeAdentro());
    }

    private int sobraEnElTexto() {
        return Math.max(0, renglones.size() * LETRA - altoDelTexto());
    }

    // ---- Ratón y teclado ----

    private int cualEsta(double x, double y) {
        if (x < izquierda + MARGEN || x >= izquierda + MARGEN + anchoDeLaLista || y < yDeAdentro() || y >= yDeAdentro() + altoDeAdentro()) {
            return -1;
        }
        int cual = (int) ((y - yDeAdentro() + corridaLaLista) / RENGLON);
        return cual < cartas.size() ? cual : -1;
    }

    @Override
    public boolean mouseClicked(double x, double y, int boton) {
        int cual = cualEsta(x, y);
        if (cual >= 0) {
            escoger(cartas.get(cual));
            return true;
        }
        return super.mouseClicked(x, y, boton);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double deLado, double deAlto) {
        if (x < xDelPapel()) {
            corridaLaLista = Math.clamp(corridaLaLista - deAlto * RENGLON, 0, sobraEnLaLista());
        } else {
            corridoElTexto = Math.clamp(corridoElTexto - deAlto * LETRA * 2, 0, sobraEnElTexto());
        }
        return true;
    }

    @Override
    public boolean keyPressed(int tecla, int codigo, int modificadores) {
        int paso = tecla == GLFW.GLFW_KEY_DOWN ? 1 : tecla == GLFW.GLFW_KEY_UP ? -1 : 0;
        if (paso != 0 && !cartas.isEmpty()) {
            int cual = Math.clamp(cartas.indexOf(escogida()) + paso, 0, cartas.size() - 1);
            escoger(cartas.get(cual));
            double y = cual * RENGLON;
            corridaLaLista = Math.clamp(corridaLaLista, Math.max(0, y + RENGLON - altoDeAdentro()), Math.max(0, y));
            return true;
        }
        if (super.keyPressed(tecla, codigo, modificadores)) {
            return true;
        }
        if (minecraft.options.keyInventory.isActiveAndMatches(InputConstants.getKey(tecla, codigo))) {
            onClose();
            return true;
        }
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- Dibujo ----

    @Override
    public void renderBackground(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        dibujo.blitSprite(PANEL, izquierda, arriba, ancho, alto);
        dibujo.drawString(font, title, izquierda + MARGEN, arriba + MARGEN, Estilo.DORADO, false);
        lista(dibujo, cualEsta(ratonX, ratonY));
        papel(dibujo);
        dibujo.drawString(font, Estilo.recortar(font, nota, ancho - MARGEN * 2 - 90), izquierda + MARGEN,
                arriba + alto - MARGEN - 11, Estilo.ERROR, false);
    }

    private void lista(GuiGraphics dibujo, int senalada) {
        int x = izquierda + MARGEN;
        int y = yDeAdentro();
        Estilo.caja(dibujo, x, y - 1, anchoDeLaLista, altoDeAdentro() + 2, Estilo.FONDO_DE_CAMPO, Estilo.BORDE);
        if (cartas.isEmpty()) {
            dibujo.drawWordWrap(font, Component.literal("No tienes cartas. Aquí llegan las que te manden los NPCs."), x + 6, y + 6,
                    anchoDeLaLista - 12, Estilo.TENUE);
        }
        dibujo.enableScissor(x + 1, y, x + anchoDeLaLista - 1, y + altoDeAdentro());
        for (int i = 0; i < cartas.size(); i++) {
            Vista una = cartas.get(i);
            int suya = y + i * RENGLON - (int) corridaLaLista;
            boolean esEsta = una.numero() == escogida;
            if (esEsta || i == senalada) {
                dibujo.fill(x + 1, suya, x + anchoDeLaLista - 1, suya + RENGLON, esEsta ? 0xff_4a3a28 : 0xff_2c2119);
            }
            boolean nueva = una.texto().isEmpty();
            if (nueva) {
                dibujo.fill(x + 5, suya + 6, x + 8, suya + 9, Estilo.DORADO);
            }
            dibujo.drawString(font, Estilo.recortar(font, una.asunto().getString(), anchoDeLaLista - 18), x + 12, suya + 3,
                    nueva ? Estilo.TEXTO : Estilo.TENUE, false);
            dibujo.drawString(font, Estilo.recortar(font, una.de(), anchoDeLaLista - 18), x + 12, suya + 13, Estilo.APAGADO, false);
        }
        dibujo.disableScissor();
        barra(dibujo, x + anchoDeLaLista - 3, y, altoDeAdentro(), corridaLaLista, sobraEnLaLista(), Estilo.BORDE);
    }

    private void papel(GuiGraphics dibujo) {
        int x = xDelPapel();
        int y = yDeAdentro();
        Vista vista = escogida();
        if (vista == null || vista.texto().isEmpty()) {
            Estilo.caja(dibujo, x, y - 1, anchoDelPapel(), altoDeAdentro() + 2, Estilo.FONDO_DE_CAMPO, Estilo.BORDE);
            if (!cartas.isEmpty()) {
                dibujo.drawCenteredString(font, vista == null ? "Escoge una para leerla" : "Sin abrir", x + anchoDelPapel() / 2,
                        y + altoDeAdentro() / 2 - 4, Estilo.TENUE);
            }
            return;
        }
        Estilo.caja(dibujo, x, y - 1, anchoDelPapel(), altoDeAdentro() + 2, PAPEL, TINTA_TENUE);
        dibujo.drawString(font, Estilo.recortar(font, vista.asunto().getString(), anchoDelPapel() - 16), x + 8, y + 6, TINTA, false);
        String cuando = vista.hace() == 0 ? "llegó hoy" : vista.hace() == 1 ? "llegó ayer" : "llegó hace " + vista.hace() + " días";
        dibujo.drawString(font, Estilo.recortar(font, "De " + vista.de() + ", " + cuando, anchoDelPapel() - 16), x + 8, y + 17, TINTA_TENUE, false);
        dibujo.fill(x + 8, y + 28, x + anchoDelPapel() - 8, y + 29, 0xff_c4b190);
        int desde = y + 33;
        dibujo.enableScissor(x, desde, x + anchoDelPapel(), desde + altoDelTexto());
        for (int i = 0; i < renglones.size(); i++) {
            int suyo = desde + i * LETRA - (int) corridoElTexto;
            if (suyo > desde - LETRA && suyo < desde + altoDelTexto()) {
                dibujo.drawString(font, renglones.get(i), x + 8, suyo, TINTA, false);
            }
        }
        dibujo.disableScissor();
        barra(dibujo, x + anchoDelPapel() - 4, desde, altoDelTexto(), corridoElTexto, sobraEnElTexto(), TINTA_TENUE);
    }

    private static void barra(GuiGraphics dibujo, int x, int y, int alto, double corrido, int sobra, int color) {
        if (sobra > 0) {
            int largo = Math.max(10, alto * alto / (alto + sobra));
            int donde = y + (int) ((alto - largo) * corrido / sobra);
            dibujo.fill(x, donde, x + 2, donde + largo, color);
        }
    }

    @Override
    public Component getNarrationMessage() {
        Vista vista = escogida();
        return vista == null || vista.texto().isEmpty() ? getTitle() : vista.asunto().copy().append(". ").append(vista.texto().get());
    }
}
