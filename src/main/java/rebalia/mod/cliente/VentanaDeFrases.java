package rebalia.mod.cliente;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import rebalia.mod.charla.Oidas;
import rebalia.mod.charla.RedDeFrases;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Campo;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.cliente.piezas.Marco;
import rebalia.mod.dialogo.Correccion;

/**
 * Ventana para corregir lo que un NPC acaba de decir, marcar que no gusta o volver a la frase anterior.
 * Funciona tanto desde el lápiz de {@link VentanaDeDialogo} como con la lista de las últimas 20 frases oídas.
 */
public final class VentanaDeFrases extends Screen {
    private static final int ANCHO_MAXIMO = 400;
    private static final int MARGEN = 10;
    private static final int ENCABEZADO = 26;
    private static final int PIE = 24;
    private static final int SEPARACION = 6;
    private static final int ALTO_BASE = 54;

    private static Screen esperaRecientes;

    private final VentanaDeDialogo origen;
    private final VentanaDeHistorial historialOrigen;
    private final Screen anterior;
    private final int turno;
    private final List<RedDeFrases.Trozo> trozos;
    private final Map<Integer, String> borradores = new HashMap<>();
    private final Map<Integer, OpinionDeFrase> opiniones = new HashMap<>();
    private final Map<Integer, String> errores = new HashMap<>();
    private final Map<Integer, String> avisos = new HashMap<>();
    private final List<Tarjeta> tarjetas = new ArrayList<>();
    private boolean dialogoCerrado;
    /** Lo último que se pidió hacer. */
    private int pedido;
    private int izquierda;
    private int arriba;
    private int ancho;
    private int alto;
    private int listaArriba;
    private int listaAlto;
    private int desplazo;
    private int totalAlto;

    private record Tarjeta(RedDeFrases.Trozo trozo, Campo campo, List<Boton> botones, List<FormattedCharSequence> lineasError, int textoY, int alto) {
    }

    private VentanaDeFrases(VentanaDeDialogo origen, VentanaDeHistorial historialOrigen, Screen anterior, int turno, List<RedDeFrases.Trozo> trozos) {
        super(Component.literal(turno == Oidas.AL_AIRE ? "Últimas frases" : "Corregir frase"));
        this.origen = origen;
        this.historialOrigen = historialOrigen;
        this.anterior = anterior;
        this.turno = turno;
        this.trozos = new ArrayList<>(trozos);
    }

    static VentanaDeFrases deDialogo(VentanaDeDialogo origen, int turno, List<RedDeFrases.Trozo> trozos) {
        return new VentanaDeFrases(origen, null, null, turno, trozos);
    }

    static VentanaDeFrases deHistorial(VentanaDeHistorial historial, String clave, List<RedDeFrases.Trozo> trozos) {
        return new VentanaDeFrases(null, historial, historial, Oidas.HISTORIAL, trozos);
    }

    VentanaDeHistorial historialDeOrigen() {
        return historialOrigen;
    }

    /** Pide al servidor las últimas 20 frases oídas (incluyendo globos) para abrirlas aquí. */
    public static void pedirUltimas(Screen volverA) {
        esperaRecientes = volverA;
        PacketDistributor.sendToServer(new RedDeFrases.Pedir());
    }

    static void abrirRecientes(List<RedDeFrases.Trozo> trozos) {
        Minecraft juego = Minecraft.getInstance();
        Screen volverA = esperaRecientes;
        esperaRecientes = null;
        if (juego.screen instanceof VentanaDeFrases abierta && abierta.turno == Oidas.AL_AIRE) {
            abierta.reemplazarLista(trozos);
            return;
        }
        juego.setScreen(new VentanaDeFrases(null, null, volverA, Oidas.AL_AIRE, trozos));
    }

    static void alCorregir(RedDeFrases.Corregida respuesta) {
        Minecraft juego = Minecraft.getInstance();
        VentanaDeDialogo dialogo = null;
        if (juego.screen instanceof VentanaDeDialogo abierta) {
            dialogo = abierta;
        } else if (juego.screen instanceof VentanaDeFrases abierta && abierta.origen != null && !abierta.dialogoCerrado) {
            dialogo = abierta.origen;
        }
        if (dialogo != null && respuesta.error().isEmpty() && respuesta.turno() != Oidas.HISTORIAL) {
            dialogo.actualizarFrase(respuesta.turno(), respuesta.trozo().frase(), respuesta.entera());
        }
        if (juego.screen instanceof VentanaDeFrases abierta) {
            abierta.recibirResultado(respuesta);
            if (respuesta.error().isEmpty() && respuesta.turno() == Oidas.HISTORIAL && abierta.historialOrigen != null) {
                abierta.historialOrigen.recargarActual();
            }
        }
    }

    VentanaDeDialogo dialogoDeOrigen() {
        return dialogoCerrado ? null : origen;
    }

    void seCerroLaCharla() {
        dialogoCerrado = true;
        if (historialOrigen != null) {
            historialOrigen.seCerroLaCharla();
        }
    }

    private void reemplazarLista(List<RedDeFrases.Trozo> nuevos) {
        trozos.clear();
        trozos.addAll(nuevos);
        desplazo = 0;
        rebuildWidgets();
    }

    private void recibirResultado(RedDeFrases.Corregida respuesta) {
        RedDeFrases.Trozo nuevo = respuesta.trozo();
        int indice = indiceDe(nuevo.numero());
        if (indice < 0) {
            return;
        }
        trozos.set(indice, nuevo);
        if (!respuesta.error().isEmpty()) {
            errores.put(nuevo.numero(), respuesta.error());
            avisos.remove(nuevo.numero());
        } else {
            errores.remove(nuevo.numero());
            borradores.put(nuevo.numero(), nuevo.ahora());
            boolean soloOpino = pedido == RedDeFrases.SOLO_NOTA;
            opiniones.get(nuevo.numero()).seGuardo(nuevo);
            String mensaje = soloOpino ? "Guardado: la frase sigue igual" : nuevo.marcado() ? "Marcada como «No me gusta»"
                    : nuevo.ahora().equals(nuevo.original()) ? "Volvió a la frase de antes" : "Corrección guardada";
            avisos.put(nuevo.numero(), mensaje);
        }
        if (origen != null) {
            origen.actualizarTrozo(nuevo);
        }
        rebuildWidgets();
    }

    private int indiceDe(int numero) {
        for (int i = 0; i < trozos.size(); i++) {
            if (trozos.get(i).numero() == numero) {
                return i;
            }
        }
        return -1;
    }

    // ---- Acomodo ----

    @Override
    protected void init() {
        ancho = Math.min(width - 16, ANCHO_MAXIMO);
        int contenido = ancho - MARGEN * 2 - 6;
        tarjetas.clear();
        totalAlto = 0;
        for (RedDeFrases.Trozo trozo : trozos) {
            Tarjeta tarjeta = crearTarjeta(trozo, contenido);
            tarjetas.add(tarjeta);
            totalAlto += tarjeta.alto + SEPARACION;
        }
        if (totalAlto > 0) {
            totalAlto -= SEPARACION;
        }
        int deseado = ENCABEZADO + Math.max(totalAlto, 28) + PIE + 8;
        alto = Math.min(height - 16, Math.max(112, deseado));
        izquierda = (width - ancho) / 2;
        arriba = (height - alto) / 2;
        listaArriba = arriba + ENCABEZADO;
        listaAlto = alto - ENCABEZADO - PIE;

        if (turno == Oidas.AL_AIRE) {
            var actualizar = Boton.justo("Actualizar", () -> PacketDistributor.sendToServer(new RedDeFrases.Pedir()));
            actualizar.setPosition(izquierda + ancho - MARGEN - actualizar.getWidth(), arriba + 6);
            addRenderableWidget(actualizar);
        }
        var cerrar = Boton.justo("Cerrar", this::onClose);
        cerrar.setPosition(izquierda + ancho - MARGEN - cerrar.getWidth(), arriba + alto - PIE + 4);
        addRenderableWidget(cerrar);

        colocarTarjetas();
        if (!tarjetas.isEmpty() && turno != Oidas.AL_AIRE) {
            setInitialFocus(tarjetas.getFirst().campo);
        }
    }

    private Tarjeta crearTarjeta(RedDeFrases.Trozo trozo, int contenido) {
        int numero = trozo.numero();
        String textoActual = borradores.getOrDefault(numero, trozo.ahora());
        var campo = new Campo(textoActual, "Escribe la frase corregida", texto -> {
            borradores.put(numero, texto);
            errores.remove(numero);
        }).ancho(contenido - 8);
        campo.setMaxLength(Correccion.LARGO_MAXIMO);
        campo.setValue(textoActual);
        campo.moveCursorToEnd(false);
        addRenderableWidget(campo);

        int altoDeOpinion = opiniones.computeIfAbsent(numero, nueva -> new OpinionDeFrase(trozo)).crear(contenido - 8, this::addRenderableWidget);
        List<Boton> botones = new ArrayList<>();
        botones.add(Boton.justo("Guardar", () -> guardar(trozo)).color(Estilo.DORADO)
                .ayuda("Guarda la frase como la dejaste y lo que hayas dicho de ella"));

        botones.add(Boton.justo("No me gusta", () -> enviar(numero, RedDeFrases.NO_ME_GUSTA, ""))
                .color(trozo.marcado() ? Estilo.ERROR : Estilo.TEXTO)
                .ayuda("Solo se dirá si no hay otra frase mejor"));
        if (trozo.marcado() || !trozo.ahora().equals(trozo.original())) {
            botones.add(Boton.justo("Volver a la de antes", () -> enviar(numero, RedDeFrases.VOLVER, ""))
                    .color(Estilo.TENUE));
        }
        botones.forEach(this::addRenderableWidget);

        String error = errores.getOrDefault(numero, "");
        List<FormattedCharSequence> lineasError = error.isEmpty() ? List.of() : font.split(Component.literal(error), contenido - 10);
        boolean conAviso = lineasError.isEmpty() && avisos.containsKey(numero);
        int extra = !lineasError.isEmpty() ? lineasError.size() * 10 + 4 : conAviso ? 13 : 0;
        int alto = ALTO_BASE + altoDeOpinion + 6;
        return new Tarjeta(trozo, campo, botones, lineasError, alto - 1, alto + extra);
    }

    /** Si solo se opinó de la frase, la frase no se toca. */
    private void guardar(RedDeFrases.Trozo trozo) {
        String texto = borradores.getOrDefault(trozo.numero(), trozo.ahora());
        boolean igual = texto.strip().equals(trozo.ahora());
        enviar(trozo.numero(), igual && opiniones.get(trozo.numero()).cambio() ? RedDeFrases.SOLO_NOTA : RedDeFrases.CAMBIAR, texto);
    }

    private void enviar(int numero, int que, String texto) {
        pedido = que;
        errores.remove(numero);
        avisos.remove(numero);
        PacketDistributor.sendToServer(new RedDeFrases.Corregir(numero, que, que == RedDeFrases.CAMBIAR ? texto : "",
                opiniones.get(numero).motivos(), opiniones.get(numero).nota()));
    }

    private void colocarTarjetas() {
        int sobra = Math.max(0, totalAlto - listaAlto);
        desplazo = Math.clamp(desplazo, 0, sobra);
        int x = izquierda + MARGEN;
        int y = listaArriba - desplazo;
        for (Tarjeta tarjeta : tarjetas) {
            int hasta = listaArriba + listaAlto;
            OpinionDeFrase.poner(tarjeta.campo, x + 4, y + 22, listaArriba, hasta);
            int botonesY = y + 22 + Estilo.ALTO + 4;
            botonesY += opiniones.get(tarjeta.trozo.numero()).colocar(x + 4, botonesY, listaArriba, hasta) + 1;
            int bx = x + 4;
            for (Boton boton : tarjeta.botones) {
                OpinionDeFrase.poner(boton, bx, botonesY, listaArriba, hasta);
                bx += boton.getWidth() + 4;
            }
            y += tarjeta.alto + SEPARACION;
        }
    }

    // ---- Entrada ----

    @Override
    public boolean mouseScrolled(double x, double y, double deLado, double deAlto) {
        int sobra = Math.max(0, totalAlto - listaAlto);
        if (sobra <= 0) {
            return false;
        }
        desplazo = Math.clamp(desplazo - (int) (deAlto * 18), 0, sobra);
        colocarTarjetas();
        return true;
    }

    @Override
    public boolean keyPressed(int tecla, int codigo, int modificadores) {
        if (tecla == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        if ((tecla == GLFW.GLFW_KEY_ENTER || tecla == GLFW.GLFW_KEY_KP_ENTER) && getFocused() instanceof Campo enfocado) {
            for (Tarjeta tarjeta : tarjetas) {
                if (tarjeta.campo == enfocado || opiniones.get(tarjeta.trozo.numero()).es(enfocado)) {
                    guardar(tarjeta.trozo);
                    return true;
                }
            }
        }
        return super.keyPressed(tecla, codigo, modificadores);
    }

    @Override
    public void onClose() {
        if (origen != null && !dialogoCerrado) {
            minecraft.setScreen(origen);
        } else {
            minecraft.setScreen(anterior);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- Dibujo ----

    @Override
    public void renderBackground(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        Marco.PANEL.dibujar(dibujo, izquierda, arriba, ancho, alto);
        dibujo.drawString(font, title, izquierda + MARGEN, arriba + 9, Estilo.DORADO, false);
        if (turno != Oidas.AL_AIRE && !trozos.isEmpty()) {
            String sub = trozos.getFirst().quien();
            dibujo.drawString(font, sub, izquierda + MARGEN + font.width(title) + 8, arriba + 9, Estilo.TENUE, false);
        } else if (turno == Oidas.AL_AIRE) {
            String sub = trozos.size() + (trozos.size() == 1 ? " trozo" : " trozos");
            dibujo.drawString(font, sub, izquierda + MARGEN + font.width(title) + 8, arriba + 9, Estilo.TENUE, false);
        }

        int contenido = ancho - MARGEN * 2 - 6;
        dibujo.enableScissor(izquierda + MARGEN - 1, listaArriba, izquierda + ancho - MARGEN + 1, listaArriba + listaAlto);
        if (tarjetas.isEmpty()) {
            dibujo.drawString(font, "Todavía no has oído ninguna frase corregible.", izquierda + MARGEN + 4, listaArriba + 8, Estilo.TENUE, false);
        } else {
            int x = izquierda + MARGEN;
            int y = listaArriba - desplazo;
            for (Tarjeta tarjeta : tarjetas) {
                if (y + tarjeta.alto >= listaArriba && y <= listaArriba + listaAlto) {
                    dibujarTarjeta(dibujo, tarjeta, x, y, contenido);
                }
                y += tarjeta.alto + SEPARACION;
            }
        }
        dibujo.disableScissor();

        Estilo.barra(dibujo, izquierda + ancho - MARGEN - 3, listaArriba, listaAlto, totalAlto, desplazo);
        String pie = dialogoCerrado ? "La charla terminó, pero aún puedes guardar." : "Los huecos como {jugador} los llena el juego.";
        dibujo.drawString(font, Estilo.recortar(font, pie, ancho - 90), izquierda + MARGEN, arriba + alto - PIE + 8,
                dialogoCerrado ? Estilo.DORADO : Estilo.APAGADO, false);
    }

    private void dibujarTarjeta(GuiGraphics dibujo, Tarjeta tarjeta, int x, int y, int anchoTarjeta) {
        RedDeFrases.Trozo trozo = tarjeta.trozo;
        Estilo.caja(dibujo, x, y, anchoTarjeta, tarjeta.alto, Estilo.FONDO_DEL_PANEL, Estilo.BORDE);
        String estado = trozo.marcado() ? " · No me gusta" : !trozo.ahora().equals(trozo.original()) ? " · Corregida" : "";
        int colorEstado = trozo.marcado() ? Estilo.ERROR : Estilo.BIEN;
        String encabezado = turno == Oidas.AL_AIRE ? trozo.quien() + " — " + trozo.dicho().getString() : trozo.dicho().getString();
        int anchoDonde = font.width(trozo.donde());
        int anchoEstado = estado.isEmpty() ? 0 : font.width(estado);
        int huecoTitulo = Math.max(40, anchoTarjeta - anchoDonde - anchoEstado - 16);
        dibujo.drawString(font, Estilo.recortar(font, encabezado, huecoTitulo), x + 5, y + 6, Estilo.TEXTO, false);
        if (!estado.isEmpty()) {
            dibujo.drawString(font, estado, x + anchoTarjeta - anchoDonde - anchoEstado - 9, y + 6, colorEstado, false);
        }
        dibujo.drawString(font, trozo.donde(), x + anchoTarjeta - anchoDonde - 5, y + 6, Estilo.APAGADO, false);

        int textoY = y + tarjeta.textoY;
        if (!tarjeta.lineasError.isEmpty()) {
            for (FormattedCharSequence linea : tarjeta.lineasError) {
                dibujo.drawString(font, linea, x + 5, textoY, Estilo.ERROR, false);
                textoY += 10;
            }
        } else if (avisos.containsKey(trozo.numero())) {
            dibujo.drawString(font, avisos.get(trozo.numero()), x + 5, textoY, Estilo.BIEN, false);
        }
    }
}
