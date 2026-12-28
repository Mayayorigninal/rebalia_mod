package rebalia.mod.cliente;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import rebalia.mod.charla.Oidas;
import rebalia.mod.charla.Red;
import rebalia.mod.charla.RedDeFrases;
import rebalia.mod.charla.RedDeVecinos;
import rebalia.mod.cliente.piezas.Marco;
import rebalia.mod.cliente.piezas.Retratos;

/**
 * La conversación con un NPC: abajo, quién habla y lo que dice; encima, lo que se le puede contestar. El mundo sigue
 * a la vista y no se detiene. Se maneja con el ratón o con Enter y las teclas del 1 al 9.
 */
final class VentanaDeDialogo extends Screen {
    private static final int ANCHO_MAXIMO = 380;
    private static final int ALTO = 72;
    private static final int MARGEN = 8;
    private static final int RENGLONES = 4;
    private static final int ALTO_DEL_RENGLON = 10;

    /** Lo que cabe de una frase. Una muy larga ocupa varias. */
    private record Pagina(int frase, Red.Hablante hablante, List<FormattedCharSequence> renglones, int letras) {
    }

    private Red.Mostrar mensaje;
    private final List<Pagina> paginas = new ArrayList<>();
    private final List<RedDeFrases.Trozo> corregibles = new ArrayList<>();
    private final BotonDeLapiz lapiz = new BotonDeLapiz();
    private final BotonDeLapiz botonHistorial = BotonDeLapiz.historial();
    private final Retratos retratos = new Retratos();
    private final List<BotonDeOpcion> botones = new ArrayList<>();
    private final MenuDeAcciones menu = new MenuDeAcciones(this::contestar);
    private final PanelDeVecino panelVecino = new PanelDeVecino();
    private int pagina;
    private double letras;
    /** Ya contestó y el servidor todavía no dice qué sigue. */
    private boolean esperando;
    private int izquierda;
    private int arriba;
    private int ancho;
    /** Cuánto subió la lista de opciones con la rueda, si no caben todas. */
    private int desplazo;

    private VentanaDeDialogo(Red.Mostrar mensaje) {
        super(Component.literal("Conversación"));
        this.mensaje = mensaje;
    }

    // ---- Lo que manda el servidor ----

    static void mostrar(Red.Mostrar mensaje) {
        if (Minecraft.getInstance().screen instanceof VentanaDeDialogo ventana) {
            ventana.seguir(mensaje);
        } else if (!mensaje.frases().isEmpty()) {
            Minecraft.getInstance().setScreen(new VentanaDeDialogo(mensaje));
        }
    }

    static void terminar() {
        Screen actual = Minecraft.getInstance().screen;
        if (actual instanceof VentanaDeDialogo) {
            Minecraft.getInstance().setScreen(null);
        } else if (actual instanceof VentanaDeFrases frases) {
            frases.seCerroLaCharla();
        } else if (actual instanceof VentanaDeHistorial historial) {
            historial.seCerroLaCharla();
        }
    }

    static void recibirDeQuien(RedDeVecinos.DeQuien llegada) {
        VentanaDeDialogo ventana = dialogoActivo();
        if (ventana != null && ventana.mensaje.turno() == llegada.turno()) {
            ventana.panelVecino.actualizar(llegada);
            if (ventana.font != null) {
                ventana.colocarLaterales();
            }
        }
    }

    private static VentanaDeDialogo dialogoActivo() {
        Screen actual = Minecraft.getInstance().screen;
        return actual instanceof VentanaDeDialogo d ? d
                : actual instanceof VentanaDeFrases f ? f.dialogoDeOrigen()
                : actual instanceof VentanaDeHistorial h ? h.dialogoDeOrigen() : null;
    }

    static void recibirCorregibles(RedDeFrases.Corregibles llegada) {
        if (llegada.turno() == Oidas.AL_AIRE) {
            VentanaDeFrases.abrirRecientes(llegada.trozos());
            return;
        }
        VentanaDeDialogo ventana = dialogoActivo();
        if (ventana != null && ventana.mensaje.turno() == llegada.turno()) {
            ventana.corregibles.clear();
            ventana.corregibles.addAll(llegada.trozos());
        }
    }

    void actualizarFrase(int turno, int indice, Component nueva) {
        if (mensaje.turno() != turno || indice < 0 || indice >= mensaje.frases().size()) {
            return;
        }
        List<Red.Frase> frases = new ArrayList<>(mensaje.frases());
        frases.set(indice, new Red.Frase(frases.get(indice).hablante(), nueva));
        mensaje = new Red.Mostrar(mensaje.turno(), mensaje.hablantes(), List.copyOf(frases), mensaje.opciones(), mensaje.acciones());
        letras = Double.MAX_VALUE;
        if (font != null) {
            paginar();
        }
    }

    void actualizarTrozo(RedDeFrases.Trozo nuevo) {
        corregibles.replaceAll(uno -> uno.numero() == nuevo.numero() ? nuevo : uno);
    }

    private void seguir(Red.Mostrar nuevo) {
        esperando = false;
        if (nuevo.frases().isEmpty()) {
            // Dice lo mismo, pero ya no se puede contestar igual.
            mensaje = new Red.Mostrar(nuevo.turno(), mensaje.hablantes(), mensaje.frases(), nuevo.opciones(), nuevo.acciones());
            menu.actualizar(mensaje.acciones());
            acomodarOpciones();
            return;
        }
        mensaje = nuevo;
        corregibles.clear();
        menu.actualizar(mensaje.acciones());
        pagina = 0;
        letras = 0;
        paginar();
        acomodarOpciones();
    }

    // ---- Acomodo ----

    @Override
    protected void init() {
        ancho = Math.min(width - 12, ANCHO_MAXIMO);
        izquierda = (width - ancho) / 2;
        arriba = height - ALTO - 2;
        menu.actualizar(mensaje.acciones());
        paginar();
        acomodarOpciones();
    }

    private void paginar() {
        paginas.clear();
        for (int indice = 0; indice < mensaje.frases().size(); indice++) {
            Red.Frase frase = mensaje.frases().get(indice);
            Red.Hablante hablante = mensaje.hablantes().get(frase.hablante());
            List<FormattedCharSequence> todos = font.split(frase.texto(), ancho - inicioDelTexto(hablante) - MARGEN);
            for (int i = 0; i < todos.size(); i += RENGLONES) {
                List<FormattedCharSequence> suyos = todos.subList(i, Math.min(i + RENGLONES, todos.size()));
                paginas.add(new Pagina(indice, hablante, suyos, suyos.stream().mapToInt(PanelDeVecino::contar).sum()));
            }
        }
        pagina = Math.clamp(pagina, 0, paginas.size() - 1);
    }

    private static int inicioDelTexto(Red.Hablante hablante) {
        return hablante.apariencia().isPresent() ? MARGEN * 2 + Retratos.LADO : MARGEN + 4;
    }

    /** Pone las opciones cuando ya terminó de hablar, y las quita mientras no. */
    private void acomodarOpciones() {
        botones.forEach(this::removeWidget);
        botones.clear();
        colocarLaterales();
        boolean listo = terminoDeHablar() && !soloSigue() && !esperando;
        if (!listo) {
            return;
        }
        // Tan angostas como se pueda y a la derecha, para no taparle la cara al NPC, que está en el centro.
        int justo = mensaje.opciones().stream().mapToInt(opcion -> BotonDeOpcion.anchoJusto(font, opcion)).max().orElse(0);
        int suyo = Math.clamp(justo, 110, ancho * 3 / 4);
        for (Red.Opcion opcion : mensaje.opciones()) {
            var boton = new BotonDeOpcion(font, suyo, botones.size() + 1, opcion, () -> contestar(opcion.numero()));
            botones.add(boton);
            addRenderableWidget(boton);
        }
        desplazo = 0;
        colocarOpciones();
    }

    private void colocarLaterales() {
        boolean intercambiar = AjustesDelCliente.INTERCAMBIAR_LADOS.get();
        boolean accionesListas = !soloSigue() && !esperando;
        menu.colocar(accionesListas, intercambiar, width, arriba);
        panelVecino.colocar(font, !intercambiar, width);
    }

    private int altoDeLasOpciones() {
        return botones.stream().mapToInt(boton -> boton.getHeight() + 2).sum();
    }

    private void colocarOpciones() {
        colocarLaterales();
        boolean intercambiar = AjustesDelCliente.INTERCAMBIAR_LADOS.get();
        int y = Math.max(arriba - 2 - altoDeLasOpciones(), 4) - desplazo;
        for (BotonDeOpcion boton : botones) {
            boton.setPosition(intercambiar ? izquierda : izquierda + ancho - boton.getWidth(), y);
            y += boton.getHeight() + 2;
            boton.visible = y <= arriba;
        }
    }

    @Override
    public boolean mouseScrolled(double x, double y, double deLado, double deAlto) {
        if (menu.mouseScrolled(x, y, deAlto)) {
            return true;
        }
        int sobra = Math.max(0, altoDeLasOpciones() - (arriba - 6));
        desplazo = Math.clamp(desplazo - (long) (deAlto * 12), 0, sobra);
        colocarOpciones();
        return true;
    }

    // ---- Avanzar y contestar ----

    private boolean terminoDeEscribir() {
        return letras >= paginas.get(pagina).letras();
    }

    private boolean terminoDeHablar() {
        return pagina == paginas.size() - 1 && terminoDeEscribir();
    }

    /** Si lo único que se puede hacer es pasar a lo siguiente. */
    private boolean soloSigue() {
        return mensaje.opciones().size() == 1 && mensaje.opciones().getFirst().texto().getString().isEmpty();
    }

    private void avanzar() {
        if (!terminoDeEscribir()) {
            letras = Double.MAX_VALUE;
            alTerminarDeEscribir();
        } else if (pagina < paginas.size() - 1) {
            pagina++;
            letras = 0;
        } else if (mensaje.opciones().isEmpty()) {
            onClose();
        } else if (soloSigue()) {
            contestar(mensaje.opciones().getFirst().numero());
        }
    }

    private void alTerminarDeEscribir() {
        if (terminoDeHablar()) {
            acomodarOpciones();
        }
    }

    private void contestar(int opcion) {
        if (!esperando) {
            esperando = true;
            PacketDistributor.sendToServer(new Red.Responder(mensaje.turno(), opcion));
            botones.forEach(boton -> boton.active = false);
        }
    }

    @Override
    public void onClose() {
        PacketDistributor.sendToServer(new Red.Responder(mensaje.turno(), Red.CERRAR));
        super.onClose();
    }

    @Override
    public void tick() {
        retratos.tick();
        if (!terminoDeEscribir()) {
            int rapidez = AjustesDelCliente.LETRAS_POR_SEGUNDO.get();
            letras = rapidez == 0 ? Double.MAX_VALUE : letras + rapidez / 20.0;
            if (terminoDeEscribir()) {
                alTerminarDeEscribir();
            }
        }
    }

    @Override
    public boolean keyPressed(int tecla, int codigo, int modificadores) {
        if (tecla >= GLFW.GLFW_KEY_1 && tecla <= GLFW.GLFW_KEY_9 || tecla >= GLFW.GLFW_KEY_KP_1 && tecla <= GLFW.GLFW_KEY_KP_9) {
            int cual = tecla >= GLFW.GLFW_KEY_KP_1 ? tecla - GLFW.GLFW_KEY_KP_1 : tecla - GLFW.GLFW_KEY_1;
            if (cual < botones.size() && botones.get(cual).active && botones.get(cual).visible) {
                botones.get(cual).playDownSound(minecraft.getSoundManager());
                botones.get(cual).onPress();
            }
            return true;
        }
        boolean aceptar = tecla == GLFW.GLFW_KEY_ENTER || tecla == GLFW.GLFW_KEY_KP_ENTER || tecla == GLFW.GLFW_KEY_SPACE;
        if (aceptar && !(getFocused() instanceof BotonDeOpcion)) {
            avanzar();
            return true;
        }
        return super.keyPressed(tecla, codigo, modificadores);
    }

    @Override
    public boolean mouseClicked(double x, double y, int boton) {
        if (boton == GLFW.GLFW_MOUSE_BUTTON_LEFT && lapiz.mouseClicked(x, y,
                () -> minecraft.setScreen(VentanaDeFrases.deDialogo(this, mensaje.turno(), trozosDeEstaPagina())))) {
            return true;
        }
        if (boton == GLFW.GLFW_MOUSE_BUTTON_LEFT && botonHistorial.mouseClicked(x, y,
                () -> VentanaDeHistorial.pedir(this, panelVecino.vecino() == null ? "" : panelVecino.vecino().clave()))) {
            return true;
        }
        if (boton == GLFW.GLFW_MOUSE_BUTTON_LEFT && menu.mouseClicked(x, y)) {
            return true;
        }
        if (super.mouseClicked(x, y, boton)) {
            return true;
        }
        if (boton == GLFW.GLFW_MOUSE_BUTTON_LEFT && y >= arriba) {
            avanzar();
            return true;
        }
        return false;
    }

    private List<RedDeFrases.Trozo> trozosDeEstaPagina() {
        if (corregibles.isEmpty() || paginas.isEmpty()) {
            return List.of();
        }
        int indice = paginas.get(pagina).frase();
        return corregibles.stream().filter(uno -> uno.frase() == indice).toList();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- Dibujo ----

    @Override
    public void render(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        super.render(dibujo, ratonX, ratonY, parcial);
        menu.dibujar(dibujo, font, ratonX, ratonY);
        panelVecino.dibujar(dibujo, font, ratonX, ratonY);
        int anchoOcurrido = botones.isEmpty() ? ancho : Math.max(100, botones.getFirst().getX() - izquierda - 6);
        panelVecino.dibujarOcurrido(dibujo, font, izquierda, arriba, anchoOcurrido, ratonX, ratonY);
        boolean conLapiz = !trozosDeEstaPagina().isEmpty();
        lapiz.colocar(conLapiz, izquierda + ancho - BotonDeLapiz.LADO - 5, arriba + 5);
        lapiz.dibujar(dibujo, font, ratonX, ratonY);
        int hx = izquierda + ancho - BotonDeLapiz.LADO - 5 - (conLapiz ? BotonDeLapiz.LADO + 3 : 0);
        botonHistorial.colocar(panelVecino.vecino() != null && !panelVecino.vecino().clave().isEmpty(), hx, arriba + 5);
        botonHistorial.dibujar(dibujo, font, ratonX, ratonY);
        if (!paginas.isEmpty()) {
            Pagina actual = paginas.get(pagina);
            PanelDeVecino.dibujarAvisoDelTexto(dibujo, font, actual.renglones(),
                    izquierda + inicioDelTexto(actual.hablante()), arriba + MARGEN + 14, izquierda + ancho - MARGEN,
                    ALTO_DEL_RENGLON, ratonX, ratonY);
        }
    }

    @Override
    public void renderBackground(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        // Sin oscurecer ni desenfocar: el NPC se sigue viendo.
        Pagina actual = paginas.get(pagina);
        Marco.PANEL.dibujar(dibujo, izquierda, arriba, ancho, ALTO);
        actual.hablante().apariencia().ifPresent(apariencia ->
                retratos.dibujar(dibujo, apariencia, izquierda + MARGEN, arriba + MARGEN, Retratos.LADO));
        int x = izquierda + inicioDelTexto(actual.hablante());
        int y = arriba + MARGEN;
        dibujo.drawString(font, actual.hablante().nombre(), x, y, 0xe0b05c, false);
        if (!actual.hablante().titulo().isEmpty()) {
            dibujo.drawString(font, actual.hablante().titulo(), x + font.width(actual.hablante().nombre()) + 6, y, 0x9a8c78, false);
        }
        y += 14;
        int quedan = (int) Math.min(letras, actual.letras());
        for (FormattedCharSequence renglon : actual.renglones()) {
            dibujo.drawString(font, PanelDeVecino.primeras(renglon, quedan), x, y, 0xf0e8da, false);
            quedan -= Math.min(quedan, PanelDeVecino.contar(renglon));
            y += ALTO_DEL_RENGLON;
        }
        if (terminoDeEscribir() && botones.isEmpty() && !esperando) {
            boolean esElFinal = pagina == paginas.size() - 1 && mensaje.opciones().isEmpty();
            String pista = esElFinal ? "Terminar ▶" : "Seguir ▶";
            dibujo.drawString(font, pista, izquierda + ancho - font.width(pista) - 6, arriba + ALTO - 12, 0xa5783c, false);
        }
    }

    @Override
    public Component getNarrationMessage() {
        Pagina actual = paginas.get(pagina);
        return Component.literal(actual.hablante().nombre() + ": ").append(mensaje.frases().stream()
                .map(Red.Frase::texto).reduce((a, b) -> a.copy().append(" ").append(b)).orElse(Component.empty()));
    }
}
