// Origen: Blockphone, common/src/main/java/dev/blockphone/client/PhoneScreen.java y LockScreen.java
package rebalia.mod.cliente.celular;

import com.mojang.logging.LogUtils;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import rebalia.mod.celular.RedDelCelular;
import rebalia.mod.datos.Hora;

/** El celular en grande: su marco, la pantalla de inicio y la aplicación abierta. Una aplicación que falla se cierra sola y no tumba el juego. */
public final class VentanaDeCelular extends Screen {
    private static final Logger REGISTRO = LogUtils.getLogger();
    private static final int ANCHO = 150;
    private static final int ALTO = 309;
    private static final int ORILLA = 6;
    private static final int RADIO = 14;
    private static final int COLOR_DEL_MARCO = 0xFF1C1C1E;
    private static final int BAJO_LA_HORA = 16;
    private static final int BAJO_EL_TITULO = 44;
    private static final int BAJO_LA_PANTALLA = 10;
    private static final int COLUMNAS = 3;
    private static final int POR_HOJA = COLUMNAS * 4;
    private static final int SIMBOLO = 28;
    private static final int ALTO_DE_FILA = 46;
    private static final long MILISEGUNDOS_DE_NOTICIA = 5000;

    private App abierta;
    private PantallaDeApp pantalla;
    private int hoja;
    private int x;
    private int y;
    private RedDelCelular.Noticia noticia;
    private long hastaCuando;

    public VentanaDeCelular() {
        super(Component.literal("Celular"));
    }

    // ---- Lo que piden las aplicaciones y la red ----

    /** Abre esa aplicación, o hace lo que haga si no tiene pantalla. */
    public void abrir(App cual) {
        cerrarApp();
        if (cual.pantalla() == null) {
            intentar(cual, () -> {
                cual.accion().run();
                return true;
            });
            return;
        }
        intentar(cual, () -> {
            pantalla = cual.pantalla().get();
            abierta = cual;
            acomodar();
            return true;
        });
    }

    /** Vuelve a pedirle a la aplicación sus campos, cuando cambia de una parte suya a otra. */
    void rehacer() {
        setFocused(null);
        acomodar();
    }

    boolean muestra(String app) {
        return abierta != null && abierta.id().equals(app);
    }

    void inicio() {
        cerrarApp();
    }

    void recibir(CustomPacketPayload mensaje) {
        if (mensaje instanceof RedDelCelular.Noticia nueva) {
            noticia = nueva;
            hastaCuando = Util.getMillis() + MILISEGUNDOS_DE_NOTICIA;
        }
        enLaApp(cual -> {
            cual.recibir(mensaje);
            return true;
        });
    }

    <T extends AbstractWidget> T conPieza(T pieza) {
        return addWidget(pieza);
    }

    void recortar(GuiGraphics dibujo, int x1, int y1, int x2, int y2) {
        float escala = escala();
        dibujo.enableScissor(Mth.floor(x1 * escala), Mth.floor(y1 * escala), Mth.ceil(x2 * escala), Mth.ceil(y2 * escala));
    }

    // ---- Vida de una aplicación ----

    @Override
    protected void init() {
        float escala = escala();
        x = Math.round((width / escala - ANCHO) / 2) + ORILLA;
        y = Math.round((height / escala - ALTO) / 2) + ORILLA;
        if (pantalla != null) {
            intentar(abierta, () -> {
                acomodar();
                return true;
            });
        }
    }

    private void acomodar() {
        clearWidgets();
        if (x > 0) {
            pantalla.poner(this, abierta, x, y + BAJO_EL_TITULO, derecha() - x, abajo() - BAJO_LA_PANTALLA - y - BAJO_EL_TITULO);
        }
    }

    private void cerrarApp() {
        clearWidgets();
        setFocused(null);
        pantalla = null;
        abierta = null;
    }

    private interface Uso {
        boolean hacer(PantallaDeApp cual);
    }

    /** Falso si no hay ninguna abierta. */
    private boolean enLaApp(Uso uso) {
        PantallaDeApp cual = pantalla;
        return cual != null && intentar(abierta, () -> uso.hacer(cual));
    }

    private boolean intentar(App cual, BooleanSupplier que) {
        try {
            return que.getAsBoolean();
        } catch (RuntimeException | LinkageError error) {
            REGISTRO.error("Falló la aplicación «{}» del celular", cual.id(), error);
            cerrarApp();
            noticia = new RedDelCelular.Noticia("«" + cual.nombre() + "» falló y se cerró. El detalle está en logs/latest.log", true);
            hastaCuando = Util.getMillis() + MILISEGUNDOS_DE_NOTICIA;
            return true;
        }
    }

    @Override
    public void tick() {
        enLaApp(cual -> {
            cual.tick();
            return true;
        });
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- Dibujo ----

    private int derecha() {
        return x + ANCHO - 2 * ORILLA;
    }

    private int abajo() {
        return y + ALTO - 2 * ORILLA;
    }

    /** Lo más grande que cabe, y si se puede con un número entero de puntos de pantalla por cada punto del celular. */
    private float escala() {
        float cabe = Math.min(1, (height - 8) / (float) ALTO);
        double porPunto = minecraft.getWindow().getGuiScale();
        int puntos = (int) Math.floor(porPunto * cabe + 1e-4);
        return cabe >= 1 || puntos < 1 || puntos < 0.75 * porPunto * cabe ? cabe : (float) (puntos / porPunto);
    }

    /** Sin fondo borroso: cuesta mucho en una computadora modesta, y así se sigue viendo el pueblo. */
    @Override
    public void render(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        float escala = escala();
        float puntos = escala * (float) minecraft.getWindow().getGuiScale();
        Nitidez.empezar(Math.abs(puntos - Math.round(puntos)) < 1e-3f ? Math.round(puntos) : 0);
        dibujo.pose().pushPose();
        dibujo.pose().scale(escala, escala, 1);
        try {
            dibujo.drawManaged(() -> todo(dibujo, Math.round(ratonX / escala), Math.round(ratonY / escala), parcial));
        } finally {
            dibujo.pose().popPose();
            Nitidez.terminar();
        }
    }

    private void todo(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        Trazos.redondo(dibujo, x - ORILLA, y - ORILLA, derecha() + ORILLA, abajo() + ORILLA, RADIO, COLOR_DEL_MARCO);
        boolean claro = false;
        if (pantalla == null) {
            dibujo.fillGradient(x, y, derecha(), abajo(), Trazos.cielo(), Trazos.suelo());
            simbolos(dibujo, ratonX, ratonY);
        } else {
            claro = Trazos.esClaro(pantalla.fondo());
            laApp(dibujo, ratonX, ratonY, parcial);
        }
        dibujo.pose().pushPose();
        // Arriba de los objetos, que se dibujan con profundidad.
        dibujo.pose().translate(0, 0, 300);
        if (noticia != null && Util.getMillis() < hastaCuando) {
            laNoticia(dibujo);
        }
        orillas(dibujo, claro ? Trazos.NEGRO : Trazos.BLANCO);
        dibujo.pose().popPose();
    }

    private void laApp(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        int fondo = pantalla.fondo();
        dibujo.fill(x, y, derecha(), abajo(), fondo);
        recortar(dibujo, x, y, derecha(), abajo());
        dibujo.pose().pushPose();
        enLaApp(cual -> {
            cual.dibujar(dibujo, ratonX, ratonY, parcial);
            List.copyOf(cual.piezas).forEach(pieza -> pieza.render(dibujo, ratonX, ratonY, parcial));
            return true;
        });
        dibujo.pose().popPose();
        dibujo.disableScissor();
        if (pantalla != null) {
            boolean senalado = Trazos.dentro(ratonX, ratonY, x, y + BAJO_LA_HORA - 2, 60, 14);
            dibujo.drawString(font, "< Regresar", x + 6, y + BAJO_LA_HORA + 2, senalado ? 0xFF64B5FF : Trazos.AZUL, false);
            dibujo.drawString(font, Trazos.recortar(pantalla.titulo(), derecha() - x - 12), x + 6, y + BAJO_LA_HORA + 16,
                    Trazos.esClaro(fondo) ? Trazos.NEGRO : Trazos.BLANCO, false);
        }
    }

    private int xDe(int lugar) {
        int columna = (derecha() - x) / COLUMNAS;
        return x + lugar % COLUMNAS * columna + (columna - SIMBOLO) / 2;
    }

    private int yDe(int lugar) {
        return y + 24 + lugar / COLUMNAS * ALTO_DE_FILA;
    }

    private void simbolos(GuiGraphics dibujo, int ratonX, int ratonY) {
        List<App> todas = Aplicaciones.visibles();
        hoja = Math.clamp(hoja, 0, Math.max(0, hojas() - 1));
        App senalada = senalada(ratonX, ratonY);
        for (int i = hoja * POR_HOJA; i < Math.min(todas.size(), (hoja + 1) * POR_HOJA); i++) {
            App cual = todas.get(i);
            int lugar = i % POR_HOJA;
            cual.simbolo().dibujar(dibujo, xDe(lugar), yDe(lugar), SIMBOLO, cual == senalada);
            int maxAncho = (derecha() - x) / COLUMNAS - 2;
            String nombre = cual.nombre();
            int anchoNombre = font.width(nombre);
            int cx = xDe(lugar) + SIMBOLO / 2;
            int ny = yDe(lugar) + SIMBOLO + 3;
            if (anchoNombre <= maxAncho) {
                dibujo.drawCenteredString(font, nombre, cx, ny, Trazos.BLANCO);
            } else {
                float esc = Math.max(0.75f, maxAncho / (float) anchoNombre);
                dibujo.pose().pushPose();
                dibujo.pose().translate(cx, ny, 0);
                dibujo.pose().scale(esc, esc, 1f);
                dibujo.drawString(font, Trazos.recortar(nombre, Math.round(maxAncho / esc)), -Math.min(anchoNombre, Math.round(maxAncho / esc)) / 2, 0, Trazos.BLANCO, true);
                dibujo.pose().popPose();
            }
        }
        int hojas = hojas();
        for (int i = 0; hojas > 1 && i < hojas; i++) {
            Trazos.circulo(dibujo, x + (derecha() - x) / 2 - (hojas - 1) * 4 + i * 8, yDe(POR_HOJA), 2, i == hoja ? Trazos.BLANCO : 0x80FFFFFF);
        }
    }

    private static int hojas() {
        return Math.max(1, Math.ceilDiv(Aplicaciones.visibles().size(), POR_HOJA));
    }

    private App senalada(double ratonX, double ratonY) {
        List<App> todas = Aplicaciones.visibles();
        for (int i = hoja * POR_HOJA; i < Math.min(todas.size(), (hoja + 1) * POR_HOJA); i++) {
            if (Trazos.dentro(ratonX, ratonY, xDe(i % POR_HOJA) - 4, yDe(i % POR_HOJA) - 2, SIMBOLO + 8, SIMBOLO + 14)) {
                return todas.get(i);
            }
        }
        return null;
    }

    private int altoDeLaNoticia() {
        return font.wordWrapHeight(noticia.texto(), derecha() - x - 10 - 14) / font.lineHeight * Trazos.RENGLON + 8;
    }

    private void laNoticia(GuiGraphics dibujo) {
        int ancho = derecha() - x - 10;
        int alto = altoDeLaNoticia();
        int arriba = y + BAJO_LA_HORA;
        int fondoNoticia = (Trazos.tarjeta() & 0x00FFFFFF) | 0xF5000000;
        Trazos.redondo(dibujo, x + 5, arriba, x + 5 + ancho, arriba + alto, 7, fondoNoticia);
        dibujo.fill(x + 9, arriba + 5, x + 11, arriba + alto - 5, noticia.esError() ? Trazos.ROJO : Trazos.VERDE);
        Trazos.parrafo(dibujo, noticia.texto(), x + 15, arriba + 5, ancho - 14, Trazos.texto());
    }

    /** La hora del mundo, la batería, la raya de abajo y las esquinas redondas. */
    private void orillas(GuiGraphics dibujo, int color) {
        dibujo.drawString(font, Hora.deTicks(minecraft.level == null ? 0 : minecraft.level.getDayTime()), x + 8, y + 4, color, false);
        int bateria = derecha() - 20;
        dibujo.fill(bateria, y + 5, bateria + 12, y + 11, color);
        dibujo.fill(bateria + 12, y + 7, bateria + 13, y + 9, color);
        int centro = x + (derecha() - x) / 2;
        Trazos.redondo(dibujo, centro - 18, y + 3, centro + 18, y + 11, 3, Trazos.NEGRO);
        dibujo.fill(centro - 22, abajo() - 6, centro + 22, abajo() - 4, color);
        Trazos.taparEsquinas(dibujo, x, y, derecha(), abajo(), RADIO - ORILLA, COLOR_DEL_MARCO);
    }

    // ---- Ratón y teclado ----

    @Override
    public boolean mouseClicked(double enX, double enY, int boton) {
        double ratonX = enX / escala();
        double ratonY = enY / escala();
        if (!Trazos.dentro(ratonX, ratonY, x - ORILLA, y - ORILLA, ANCHO, ALTO)) {
            onClose();
            return true;
        }
        if (noticia != null && Util.getMillis() < hastaCuando
                && Trazos.dentro(ratonX, ratonY, x, y + BAJO_LA_HORA, derecha() - x, altoDeLaNoticia() + 6)) {
            // Un clic la quita, para no esperar a que se vaya sola.
            noticia = null;
            return true;
        }
        if (pantalla == null) {
            App cual = boton == GLFW.GLFW_MOUSE_BUTTON_LEFT ? senalada(ratonX, ratonY) : null;
            if (cual != null) {
                abrir(cual);
            }
            return true;
        }
        if (Trazos.dentro(ratonX, ratonY, x + (derecha() - x) / 2 - 24, abajo() - 9, 48, 9)) {
            inicio();
            return true;
        }
        if (Trazos.dentro(ratonX, ratonY, x, y + BAJO_LA_HORA - 2, 60, 14)) {
            regresar();
            return true;
        }
        setFocused(null);
        return super.mouseClicked(ratonX, ratonY, boton) || enLaApp(cual -> cual.clic(ratonX, ratonY, boton));
    }

    @Override
    public boolean mouseDragged(double enX, double enY, int boton, double cuantoX, double cuantoY) {
        float escala = escala();
        return enLaApp(cual -> cual.arrastrar(enX / escala, enY / escala, cuantoX / escala, cuantoY / escala));
    }

    @Override
    public boolean mouseReleased(double enX, double enY, int boton) {
        return super.mouseReleased(enX / escala(), enY / escala(), boton);
    }

    @Override
    public boolean mouseScrolled(double enX, double enY, double lado, double cuanto) {
        if (pantalla == null) {
            hoja = Mth.clamp(hoja - Mth.sign(cuanto), 0, hojas() - 1);
            return true;
        }
        return enLaApp(cual -> cual.rueda(enX / escala(), enY / escala(), cuanto));
    }

    private void regresar() {
        if (!enLaApp(PantallaDeApp::regresar)) {
            inicio();
        }
    }

    @Override
    public boolean keyPressed(int tecla, int codigo, int modificadores) {
        if (pantalla == null) {
            if (minecraft.options.keyInventory.matches(tecla, codigo)) {
                onClose();
                return true;
            }
            return super.keyPressed(tecla, codigo, modificadores);
        }
        if (enLaApp(cual -> cual.tecla(tecla))) {
            return true;
        }
        if (tecla == GLFW.GLFW_KEY_ESCAPE) {
            regresar();
            return true;
        }
        return getFocused() instanceof EditBox campo ? campo.keyPressed(tecla, codigo, modificadores) : super.keyPressed(tecla, codigo, modificadores);
    }
}
