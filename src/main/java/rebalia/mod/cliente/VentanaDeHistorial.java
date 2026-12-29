package rebalia.mod.cliente;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import rebalia.mod.charla.RedDeVecinos;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.cliente.piezas.Marco;

/**
 * Historial de conversaciones: lista de personajes con quienes has hablado y, al elegir uno, todo lo que se han dicho
 * distinguiendo diálogo, rumor y evento, con lápiz en cada línea corregible.
 */
final class VentanaDeHistorial extends Screen {
    private static final int ANCHO_MAXIMO = 420;
    private static final int MARGEN = 10;
    private static final int ENCABEZADO = 26;
    private static final int PIE = 24;
    private static final int ALTO_CONOCIDO = 24;
    private static final int SEPARACION = 5;
    private static final int COLOR_RUMOR = 0xff_C9A6F0;
    private static final int COLOR_EVENTO = 0xff_8FD6C4;
    private static final int FONDO_EVENTO = 0xff_172421;
    private static final int FONDO_RUMOR = 0xff_231b2b;

    private static VentanaDeDialogo dialogoEsperando;

    private final VentanaDeDialogo origen;
    private boolean dialogoCerrado;
    private List<RedDeVecinos.Conocido> conocidos;
    private RedDeVecinos.Historial historial;
    private final List<Entrada> entradas = new ArrayList<>();
    private int izquierda, arriba, ancho, alto, listaArriba, listaAlto, desplazo, totalAlto;
    private boolean bajarAlFondo;

    private record Entrada(RedDeVecinos.Linea linea, String iconoHumor, List<FormattedCharSequence> estado,
            List<FormattedCharSequence> renglones, int altoEstado, int alto) {
    }

    private VentanaDeHistorial(VentanaDeDialogo origen, List<RedDeVecinos.Conocido> conocidos, RedDeVecinos.Historial historial) {
        super(Component.literal("Historial"));
        this.origen = origen;
        this.conocidos = conocidos;
        this.historial = historial;
        this.bajarAlFondo = historial != null;
    }

    static void pedir(VentanaDeDialogo origen, String clave) {
        dialogoEsperando = origen;
        PacketDistributor.sendToServer(new RedDeVecinos.PedirHistorial(clave == null ? "" : clave));
    }

    static void mostrarConocidos(RedDeVecinos.Conocidos llegada) {
        Minecraft juego = Minecraft.getInstance();
        VentanaDeDialogo volverA = dialogoEsperando;
        dialogoEsperando = null;
        if (juego.screen instanceof VentanaDeHistorial abierta) {
            abierta.conocidos = llegada.todos();
            abierta.historial = null;
            abierta.desplazo = 0;
            abierta.rebuildWidgets();
            return;
        }
        if (juego.screen instanceof VentanaDeDialogo dialogo && volverA == null) {
            volverA = dialogo;
        }
        juego.setScreen(new VentanaDeHistorial(volverA, llegada.todos(), null));
    }

    static void mostrarHistorial(RedDeVecinos.Historial llegada) {
        Minecraft juego = Minecraft.getInstance();
        VentanaDeDialogo volverA = dialogoEsperando;
        dialogoEsperando = null;
        if (juego.screen instanceof VentanaDeHistorial abierta) {
            boolean mismo = abierta.historial != null && abierta.historial.clave().equals(llegada.clave());
            abierta.historial = llegada;
            abierta.bajarAlFondo = !mismo;
            abierta.rebuildWidgets();
            return;
        }
        if (juego.screen instanceof VentanaDeFrases frases && frases.historialDeOrigen() != null) {
            frases.historialDeOrigen().historial = llegada;
            return;
        }
        if (juego.screen instanceof VentanaDeDialogo dialogo && volverA == null) {
            volverA = dialogo;
        }
        juego.setScreen(new VentanaDeHistorial(volverA, null, llegada));
    }

    void recargarActual() {
        if (historial != null) {
            PacketDistributor.sendToServer(new RedDeVecinos.PedirHistorial(historial.clave()));
        }
    }

    void seCerroLaCharla() {
        dialogoCerrado = true;
    }

    VentanaDeDialogo dialogoDeOrigen() {
        return dialogoCerrado ? null : origen;
    }

    // ---- Acomodo ----

    @Override
    protected void init() {
        ancho = Math.min(width - 16, ANCHO_MAXIMO);
        alto = Math.min(height - 16, 260);
        izquierda = (width - ancho) / 2;
        arriba = (height - alto) / 2;
        listaArriba = arriba + ENCABEZADO;
        listaAlto = alto - ENCABEZADO - PIE;

        if (historial != null) {
            var volver = Boton.justo("← Personajes", () -> PacketDistributor.sendToServer(new RedDeVecinos.PedirHistorial("")));
            volver.setPosition(izquierda + ancho - MARGEN - volver.getWidth(), arriba + 6);
            addRenderableWidget(volver);
            armarEntradas();
        } else {
            entradas.clear();
            totalAlto = conocidos == null ? 0 : conocidos.size() * (ALTO_CONOCIDO + 3);
        }

        var cerrar = Boton.justo("Cerrar", this::onClose);
        cerrar.setPosition(izquierda + ancho - MARGEN - cerrar.getWidth(), arriba + alto - PIE + 4);
        addRenderableWidget(cerrar);

        int maxD = Math.max(0, totalAlto - listaAlto);
        desplazo = bajarAlFondo ? maxD : Math.clamp(desplazo, 0, maxD);
        bajarAlFondo = false;
    }

    private void armarEntradas() {
        entradas.clear();
        totalAlto = 0;
        int anchoTexto = ancho - MARGEN * 2 - 22;
        for (RedDeVecinos.Linea linea : historial.lineas()) {
            int maxLinea = linea.trozos().isEmpty() ? anchoTexto : anchoTexto - BotonDeLapiz.LADO - 6;
            String iconoHumor = PanelDeVecino.iconoDeHumor(linea.estaba());
            String resumen = PanelDeVecino.resumenEstaba(linea.estaba());
            int maxEstado = Math.max(60, maxLinea - (iconoHumor.isEmpty() ? 0 : 12));
            List<FormattedCharSequence> estado = resumen.isEmpty() ? List.of() : font.split(Component.literal(resumen), maxEstado);
            int altoEstado = estado.isEmpty() ? 0 : estado.size() * 9 + 4;
            List<FormattedCharSequence> renglones = font.split(linea.texto(), Math.max(60, maxLinea));
            int h = 18 + altoEstado + Math.max(1, renglones.size()) * 10 + 4;
            entradas.add(new Entrada(linea, iconoHumor, estado, renglones, altoEstado, h));
            totalAlto += h + SEPARACION;
        }
        if (totalAlto > 0) {
            totalAlto -= SEPARACION;
        }
    }

    // ---- Entrada ----

    @Override
    public boolean mouseScrolled(double x, double y, double deLado, double deAlto) {
        int maxD = Math.max(0, totalAlto - listaAlto);
        if (maxD <= 0) {
            return false;
        }
        desplazo = Math.clamp(desplazo - (int) (deAlto * 20), 0, maxD);
        return true;
    }

    @Override
    public boolean mouseClicked(double x, double y, int boton) {
        if (super.mouseClicked(x, y, boton)) {
            return true;
        }
        if (boton != GLFW.GLFW_MOUSE_BUTTON_LEFT || y < listaArriba || y >= listaArriba + listaAlto
                || x < izquierda + MARGEN || x >= izquierda + ancho - MARGEN) {
            return false;
        }
        if (historial == null && conocidos != null) {
            int cual = (int) ((y - listaArriba + desplazo) / (ALTO_CONOCIDO + 3));
            if (cual >= 0 && cual < conocidos.size()) {
                sonar();
                PacketDistributor.sendToServer(new RedDeVecinos.PedirHistorial(conocidos.get(cual).clave()));
                return true;
            }
            return false;
        }
        if (historial != null) {
            int contenido = ancho - MARGEN * 2 - (totalAlto > listaAlto ? 6 : 0);
            int curY = listaArriba - desplazo;
            for (Entrada entrada : entradas) {
                if (!entrada.linea.trozos().isEmpty()) {
                    int lx = izquierda + MARGEN + contenido - BotonDeLapiz.LADO - 4;
                    int ly = curY + 4;
                    if (x >= lx && x < lx + BotonDeLapiz.LADO && y >= ly && y < ly + BotonDeLapiz.LADO) {
                        sonar();
                        minecraft.setScreen(VentanaDeFrases.deHistorial(this, historial.clave(), entrada.linea.trozos()));
                        return true;
                    }
                }
                curY += entrada.alto + SEPARACION;
            }
        }
        return false;
    }

    @Override
    public boolean keyPressed(int tecla, int codigo, int modificadores) {
        if (tecla == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        if ((tecla == GLFW.GLFW_KEY_ENTER || tecla == GLFW.GLFW_KEY_KP_ENTER)
                && historial == null && conocidos != null && !conocidos.isEmpty()) {
            sonar();
            PacketDistributor.sendToServer(new RedDeVecinos.PedirHistorial(conocidos.getFirst().clave()));
            return true;
        }
        return super.keyPressed(tecla, codigo, modificadores);
    }

    @Override
    public void onClose() {
        if (origen != null && !dialogoCerrado) {
            minecraft.setScreen(origen);
        } else {
            minecraft.setScreen(null);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- Dibujo ----

    @Override
    public void render(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        super.render(dibujo, ratonX, ratonY, parcial);
        if (historial != null && ratonY >= listaArriba && ratonY < listaArriba + listaAlto) {
            dibujarAvisosDeHistorial(dibujo, ratonX, ratonY);
        }
    }

    @Override
    public void renderBackground(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        Marco.PANEL.dibujar(dibujo, izquierda, arriba, ancho, alto);
        String titulo = historial == null ? "Historial de personajes" : historial.nombre();
        dibujo.drawString(font, titulo, izquierda + MARGEN, arriba + 9, Estilo.DORADO, false);
        int nConocidos = conocidos == null ? 0 : conocidos.size();
        String sub = historial == null
                ? nConocidos + (nConocidos == 1 ? " personaje" : " personajes")
                : historial.lineas().size() + (historial.lineas().size() == 1 ? " línea" : " líneas");
        dibujo.drawString(font, sub, izquierda + MARGEN + font.width(titulo) + 8, arriba + 9, Estilo.TENUE, false);

        int contenido = ancho - MARGEN * 2 - (totalAlto > listaAlto ? 6 : 0);
        dibujo.enableScissor(izquierda + MARGEN - 1, listaArriba, izquierda + ancho - MARGEN + 1, listaArriba + listaAlto);
        if (historial == null) {
            dibujarConocidos(dibujo, contenido, ratonX, ratonY);
        } else {
            dibujarLineas(dibujo, contenido, ratonX, ratonY);
        }
        dibujo.disableScissor();

        dibujarBarra(dibujo);
        String pie = historial == null ? "Elige un personaje para ver lo hablado."
                : "Diálogo normal · Morado: rumor · Verde agua: evento real.";
        dibujo.drawString(font, Estilo.recortar(font, pie, ancho - 85), izquierda + MARGEN, arriba + alto - PIE + 8, Estilo.APAGADO, false);
    }

    private void dibujarConocidos(GuiGraphics dibujo, int contenido, int ratonX, int ratonY) {
        if (conocidos == null || conocidos.isEmpty()) {
            dibujo.drawString(font, "Todavía no has hablado con nadie.", izquierda + MARGEN + 4, listaArriba + 8, Estilo.TENUE, false);
            return;
        }
        int x = izquierda + MARGEN;
        int y = listaArriba - desplazo;
        for (RedDeVecinos.Conocido uno : conocidos) {
            if (y + ALTO_CONOCIDO >= listaArriba && y <= listaArriba + listaAlto) {
                boolean hover = ratonX >= x && ratonX < x + contenido && ratonY >= y && ratonY < y + ALTO_CONOCIDO
                        && ratonY >= listaArriba && ratonY < listaArriba + listaAlto;
                Estilo.caja(dibujo, x, y, contenido, ALTO_CONOCIDO, hover ? 0xff_3a2d21 : Estilo.FONDO_DEL_PANEL,
                        hover ? Estilo.DORADO : Estilo.BORDE);
                dibujo.drawString(font, uno.nombre(), x + 6, y + 4, Estilo.DORADO, false);
                dibujo.drawString(font, uno.cuando(), x + 6, y + 14, Estilo.TENUE, false);
                String cant = uno.lineas() + (uno.lineas() == 1 ? " línea" : " líneas");
                dibujo.drawString(font, cant, x + contenido - font.width(cant) - 6, y + 8, Estilo.APAGADO, false);
            }
            y += ALTO_CONOCIDO + 3;
        }
    }

    private void dibujarLineas(GuiGraphics dibujo, int contenido, int ratonX, int ratonY) {
        if (entradas.isEmpty()) {
            dibujo.drawString(font, "Sin líneas guardadas todavía.", izquierda + MARGEN + 4, listaArriba + 8, Estilo.TENUE, false);
            return;
        }
        int x = izquierda + MARGEN;
        int y = listaArriba - desplazo;
        for (Entrada entrada : entradas) {
            if (y + entrada.alto >= listaArriba && y <= listaArriba + listaAlto) {
                RedDeVecinos.Linea linea = entrada.linea;
                boolean esEvento = "evento".equals(linea.tipo());
                boolean esRumor = "rumor".equals(linea.tipo());
                boolean esJugador = "jugador".equals(linea.tipo());
                int fondo = esEvento ? FONDO_EVENTO : esRumor ? FONDO_RUMOR : Estilo.FONDO_DEL_PANEL;
                int acento = esEvento ? COLOR_EVENTO : esRumor ? COLOR_RUMOR : esJugador ? Estilo.DORADO : Estilo.BORDE;
                Estilo.caja(dibujo, x, y, contenido, entrada.alto, fondo, Estilo.BORDE);
                dibujo.fill(x + 1, y + 1, x + 3, y + entrada.alto - 1, acento);

                int tx = x + 7;
                String etiqueta = esEvento ? "Evento" : esJugador ? "Tú" : linea.quien().isEmpty() ? historial.nombre() : linea.quien();
                dibujo.drawString(font, etiqueta, tx, y + 4, esEvento ? COLOR_EVENTO : esJugador ? Estilo.TEXTO : Estilo.DORADO, false);
                int sigX = tx + font.width(etiqueta) + 6;
                if (esRumor) {
                    dibujo.drawString(font, "[Rumor]", sigX, y + 4, COLOR_RUMOR, false);
                    sigX += font.width("[Rumor]") + 6;
                }
                dibujo.drawString(font, linea.cuando(), sigX, y + 4, Estilo.APAGADO, false);

                if (!linea.trozos().isEmpty()) {
                    int lx = x + contenido - BotonDeLapiz.LADO - 4;
                    int ly = y + 4;
                    boolean hoverL = ratonX >= lx && ratonX < lx + BotonDeLapiz.LADO && ratonY >= ly && ratonY < ly + BotonDeLapiz.LADO;
                    BotonDeLapiz.dibujarIconoLapiz(dibujo, lx, ly, hoverL);
                }

                int ry = y + 16;
                if (!entrada.estado.isEmpty()) {
                    int ex = tx;
                    if (!entrada.iconoHumor.isEmpty()) {
                        PanelDeVecino.dibujarIcono(dibujo, entrada.iconoHumor, ex, ry);
                        ex += 12;
                    }
                    for (FormattedCharSequence lineaEstado : entrada.estado) {
                        dibujo.drawString(font, lineaEstado, ex, ry, 0xff_c4b299, false);
                        ry += 9;
                    }
                    ry += 4;
                }
                for (FormattedCharSequence renglon : entrada.renglones) {
                    dibujo.drawString(font, renglon, tx, ry, Estilo.TEXTO, false);
                    ry += 10;
                }
            }
            y += entrada.alto + SEPARACION;
        }
    }

    private void dibujarAvisosDeHistorial(GuiGraphics dibujo, int ratonX, int ratonY) {
        int contenido = ancho - MARGEN * 2 - (totalAlto > listaAlto ? 6 : 0);
        int x = izquierda + MARGEN;
        int y = listaArriba - desplazo;
        for (Entrada entrada : entradas) {
            if (!entrada.linea.trozos().isEmpty()) {
                int lx = x + contenido - BotonDeLapiz.LADO - 4;
                int ly = y + 4;
                if (ratonX >= lx && ratonX < lx + BotonDeLapiz.LADO && ratonY >= ly && ratonY < ly + BotonDeLapiz.LADO) {
                    dibujo.renderTooltip(font, Component.literal("Corregir esta frase"), ratonX, ratonY);
                    return;
                }
            }
            int ry = y + 16;
            if (entrada.altoEstado > 0) {
                if (ratonY >= ry - 1 && ratonY < ry + entrada.altoEstado - 2 && ratonX >= x + 7 && ratonX < x + contenido - 18) {
                    dibujo.renderTooltip(font, PanelDeVecino.tooltipDeDatos(font, entrada.linea.estaba()), ratonX, ratonY);
                    return;
                }
                ry += entrada.altoEstado;
            }
            PanelDeVecino.dibujarAvisoDelTexto(dibujo, font, entrada.renglones, x + 7, ry, x + contenido, 10, ratonX, ratonY);
            y += entrada.alto + SEPARACION;
        }
    }

    private void dibujarBarra(GuiGraphics dibujo) {
        if (totalAlto <= listaAlto) {
            return;
        }
        int x = izquierda + ancho - MARGEN - 3;
        int largo = Math.max(16, listaAlto * listaAlto / totalAlto);
        int y = listaArriba + (listaAlto - largo) * desplazo / Math.max(1, totalAlto - listaAlto);
        dibujo.fill(x, listaArriba, x + 3, listaArriba + listaAlto, Estilo.FONDO_DE_CAMPO);
        dibujo.fill(x, y, x + 3, y + largo, Estilo.DORADO);
    }

    private static void sonar() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
    }
}
