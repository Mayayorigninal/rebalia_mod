package rebalia.mod.cliente.editor;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.apariencia.Prenda;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.datos.Guardador;
import rebalia.mod.datos.Hoja;
import rebalia.mod.datos.Problema;
import rebalia.mod.datos.VistaPrevia;
import rebalia.mod.editor.RedDelEditor;

/** La ventana para cambiar un archivo: pestañas arriba, cómo se ve a la izquierda y guardar abajo. */
final class Editor extends PantallaDelEditor {
    private static final int ARRIBA = 33;
    private static final int PIE = 21;

    private final Documento documento;
    private final List<Pestana> pestanas = new ArrayList<>();
    private Pestana actual;
    private Panel panel;
    private Panel columna;
    private Maniqui maniqui;
    private Boton guardar;
    private Boton deshacer;
    private Boton rehacer;
    private Boton problemas;
    private boolean porRearmar;
    private boolean alFinal;
    /** Lo que se mandó a guardar y aún no tiene respuesta, o null. */
    private String mandado;
    private boolean borrando;
    private boolean cerrarAlGuardar;
    private boolean guardarEncima;
    private Apariencia apariencia;
    private int versionDeLaApariencia = -1;

    Editor(Documento documento, PantallaDelEditor anterior) {
        super("Editor", anterior);
        this.documento = documento;
        switch (documento.carpeta()) {
            case "npcs" -> pestanas.addAll(List.of(new Identidad(this), new Cuerpo(this), new Ropa(this), new Pelo(this),
                    new Rutina(this), new Dialogos(this), new Frases(this), new Tiendas(this),
                    new Peleas(this)));
            case "agendas" -> pestanas.add(new Rutina(this));
            case "dias" -> pestanas.add(new Cuando(this));
            case "dialogos" -> pestanas.add(new Dialogos(this));
            case "repertorios" -> pestanas.add(new Frases(this));
            case "tiendas" -> pestanas.add(new Tiendas(this));
            case "cartas" -> pestanas.add(new EscribirCarta(this));
            case "prendas" -> pestanas.add(new DatosDePrenda(this));
            case "apariencias" -> pestanas.addAll(List.of(new Cuerpo(this), new Ropa(this), new Pelo(this)));
            default -> { }
        }
        pestanas.add(new TextoDelArchivo(this));
        pestanas.add(new Versiones(this));
        actual = pestanas.getFirst();
    }

    Documento documento() {
        return documento;
    }

    boolean esNpc() {
        return documento.carpeta().equals("npcs");
    }

    /** Si lo que se edita es cómo se ve alguien: un NPC o una apariencia guardada. */
    boolean tieneCuerpo() {
        return esNpc() || documento.carpeta().equals("apariencias");
    }

    /** La prenda que se edita, como está en el servidor, o null. */
    Prenda prenda() {
        return documento.carpeta().equals("prendas") ? Mostrador.catalogo().propia(documento.id()) : null;
    }

    /** Cómo se ve con los cambios que aún no se guardan. Null si está mal escrito. */
    Apariencia apariencia() {
        if (versionDeLaApariencia != documento.version() && documento.hoja() != null) {
            versionDeLaApariencia = documento.version();
            Prenda suya = prenda();
            Prenda.Tipo tipo = Prenda.Tipo.conNombre(documento.hoja().texto("tipo"));
            apariencia = suya == null ? VistaPrevia.de(documento.archivo(), documento.hoja(), Mostrador.catalogo())
                    : Vestidor.probando(suya.parte(), tipo == null ? Prenda.Tipo.ROPA : tipo, suya.delgada(),
                    !documento.hoja().texto("genero").equals("hombre"));
        }
        return apariencia;
    }

    /** Se pone lo que se acaba de subir. */
    void ponerse(String prenda, Prenda.Tipo tipo) {
        if (documento.hoja() != null) {
            boolean mujer = apariencia().mujer();
            cambiar("", hoja -> Vestidor.ponerse(hoja, prenda, tipo, mujer));
            avisar("Subida y puesta. Falta guardar", false);
            rearmar();
        }
    }

    @Override
    public void onFilesDrop(List<Path> rutas) {
        if (tieneCuerpo()) {
            new SubirPrenda().con(rutas.getFirst()).abrir();
        }
    }

    // ---- Cambiar ----

    void cambiar(String campo, Consumer<Hoja> cambio) {
        String malo = documento.cambiar(campo, cambio);
        if (malo != null) {
            avisar(malo, true);
        }
    }

    /** Vuelve a llenar la pestaña antes del siguiente cuadro. */
    void rearmar() {
        porRearmar = true;
    }

    /** Además, baja hasta lo recién agregado. */
    void rearmarAlFinal() {
        porRearmar = true;
        alFinal = true;
    }

    void rearmarDesdeArriba() {
        panel.desplazar(0);
        porRearmar = true;
    }

    /** Vuelve a acomodar la ventana, porque la pestaña necesita otras columnas. */
    void reacomodar() {
        rebuildWidgets();
    }

    private void ver(Pestana cual) {
        actual = cual;
        panel = null;
        rebuildWidgets();
    }

    void verTexto() {
        ver(pestanas.stream().filter(TextoDelArchivo.class::isInstance).findFirst().orElseThrow());
    }

    private void pasar(Runnable cambio) {
        cambio.run();
        rearmar();
    }

    // ---- Guardar ----

    void guardar() {
        if (mandado != null) {
            return;
        }
        if (documento.hoja() == null) {
            avisar("No se puede guardar: " + documento.error(), true);
            return;
        }
        mandado = documento.texto();
        Mostrador.guardar(documento, mandado);
    }

    void borrar() {
        mandado = "";
        borrando = true;
        Mostrador.guardar(documento, null);
    }

    void dejarDeEsperar() {
        mandado = null;
        borrando = false;
        cerrarAlGuardar = false;
        guardarEncima = false;
    }

    void alResponder(Guardador.Fin fin, String huella, List<Problema> lista) {
        String suyo = mandado == null ? documento.texto() : mandado;
        boolean seBorro = borrando;
        boolean cerrar = cerrarAlGuardar;
        dejarDeEsperar();
        switch (fin) {
            case GUARDADO -> {
                documento.alGuardar(suyo, huella, lista);
                if (seBorro) {
                    avisar("Borrado. Si fue sin querer, «Guardar» lo trae de vuelta", false);
                } else {
                    avisar(lista.isEmpty() ? "Guardado. Ya se ve en el juego" : "Guardado, con avisos", false);
                }
                if (cerrar) {
                    volver();
                    return;
                }
                if (!seBorro) {
                    // Para que la copia recién hecha salga en «Versiones».
                    Mostrador.pedir(documento.archivo());
                }
            }
            case RECHAZADO -> {
                documento.alRechazar(lista);
                avisar("No se guardó", true);
                new Avisos(this).abrir();
            }
            case CAMBIO_MIENTRAS -> new Preguntar("Alguien más lo cambió",
                    "Mientras lo editabas, otra persona guardó este archivo. Puedes ver lo suyo, que reemplaza lo que llevas aquí, "
                            + "o guardar lo tuyo encima. De las dos formas queda una copia en «Versiones».")
                    .respuesta("Ver lo suyo", Estilo.TEXTO, () -> Mostrador.pedir(documento.archivo()))
                    .respuesta("Guardar lo mío", Estilo.DORADO, () -> {
                        guardarEncima = true;
                        Mostrador.pedir(documento.archivo());
                    }).abrir();
        }
        rearmar();
    }

    /** Llegó otra vez este archivo: una copia, o lo que guardó alguien más. */
    void alLlegar(RedDelEditor.Archivo archivo) {
        documento.copias(archivo.copias());
        if (archivo.deCopia()) {
            documento.escribir("", archivo.texto());
            avisar("Así estaba. Guarda para dejarlo así, o deshaz para volver a lo de ahora", false);
        } else if (guardarEncima) {
            guardarEncima = false;
            documento.ponerEncimaDe(archivo.huella());
            guardar();
        } else if (!archivo.huella().equals(documento.huella())) {
            documento.recargar(archivo.huella(), archivo.texto());
        }
        rearmar();
    }

    @Override
    void alCambiarElIndice() {
        versionDeLaApariencia = -1;
        rearmar();
    }

    @Override
    public void onClose() {
        if (!documento.sinGuardar() || !documento.existe() && documento.texto().isEmpty()) {
            volver();
            return;
        }
        new Preguntar("Hay cambios sin guardar", "¿Qué hacemos con lo que cambiaste en «" + documento.archivo() + "»?")
                .respuesta("Descartar", Estilo.ERROR, this::volver)
                .respuesta("Guardar y salir", Estilo.DORADO, () -> {
                    cerrarAlGuardar = true;
                    guardar();
                }).abrir();
    }

    // ---- Acomodo ----

    @Override
    protected void init() {
        double desplazo = panel == null ? 0 : panel.desplazo();
        ponerPestanas();
        int alto = height - ARRIBA - PIE;
        int lado = Math.clamp(width * 27L / 100, 92, 190);
        boolean conLado = actual.conColumna() || (tieneCuerpo() || prenda() != null) && !actual.sirveMalEscrito();
        columna = actual.conColumna() ? addRenderableWidget(new Panel(4, ARRIBA, lado, alto)) : null;
        if (conLado && !actual.conColumna()) {
            if (maniqui == null || maniqui.getWidth() != lado || maniqui.getHeight() != alto) {
                maniqui = new Maniqui(4, ARRIBA, lado, alto, this::apariencia);
            }
            maniqui.mirarLaCara(actual.miraLaCara());
            addRenderableWidget(maniqui);
        }
        int x = conLado ? lado + 8 : 4;
        panel = addRenderableWidget(new Panel(x, ARRIBA, width - x - 4, alto));
        ponerPie();
        llenar();
        panel.desplazar(desplazo);
    }

    private void ponerPestanas() {
        List<Boton> botones = pestanas.stream().map(una -> Boton.justo(una.nombre(), () -> ver(una)).encendido(una == actual)).toList();
        int todos = botones.stream().mapToInt(Boton::getWidth).sum() + (botones.size() - 1) * 2;
        // En una pantalla chica se aprietan un poco para que quepan todas.
        int sobra = Math.max(0, todos - (width - 8));
        int x = 4;
        for (int i = 0; i < botones.size(); i++) {
            Boton boton = botones.get(i);
            boton.setWidth(boton.getWidth() - sobra * (i + 1) / botones.size() + sobra * i / botones.size());
            boton.setPosition(x, 15);
            x += boton.getWidth() + 2;
            addRenderableWidget(boton);
        }
    }

    private void ponerPie() {
        int y = height - PIE + 3;
        guardar = Boton.justo("Guardar", this::guardar).color(Estilo.DORADO).ayuda("Ctrl + S");
        deshacer = Boton.justo("Deshacer", () -> pasar(documento::deshacer)).ayuda("Ctrl + Z");
        rehacer = Boton.justo("Rehacer", () -> pasar(documento::rehacer)).ayuda("Ctrl + Y");
        int x = 4;
        for (Boton boton : List.of(guardar, deshacer, rehacer)) {
            boton.setPosition(x, y);
            x += boton.getWidth() + Estilo.ESPACIO;
            addRenderableWidget(boton);
        }
        var volver = Boton.justo(anterior == null ? "Cerrar" : "Volver", this::onClose);
        volver.setPosition(width - 4 - volver.getWidth(), y);
        addRenderableWidget(volver);
        problemas = Boton.justo("Qué corregir", () -> new Avisos(this).abrir());
        problemas.setPosition(volver.getX() - Estilo.ESPACIO - problemas.getWidth(), y);
        addRenderableWidget(problemas);
    }

    private void llenar() {
        for (Panel uno : columna == null ? List.of(panel) : List.of(columna, panel)) {
            uno.vaciar();
            if (documento.hoja() == null && !actual.sirveMalEscrito()) {
                uno.nota(uno == panel ? "El archivo está mal escrito, así que solo se puede corregir en la pestaña «Texto»: "
                        + documento.error() : "");
            } else if (uno == panel) {
                actual.llenar(uno);
            } else {
                actual.llenarColumna(uno);
            }
            uno.acomodar();
        }
    }

    @Override
    public void tick() {
        if (maniqui != null) {
            maniqui.tick();
        }
    }

    @Override
    public void render(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        if (porRearmar) {
            porRearmar = false;
            llenar();
            if (alFinal) {
                alFinal = false;
                panel.irAlFinal();
            }
        }
        guardar.active = documento.sinGuardar() && mandado == null;
        deshacer.active = documento.puedeDeshacer();
        rehacer.active = documento.puedeRehacer();
        problemas.visible = !documento.problemas().isEmpty();
        problemas.color(documento.tieneErrores() ? Estilo.ERROR : Estilo.DORADO);
        super.render(dibujo, ratonX, ratonY, parcial);
        String nombre = (tieneCuerpo() || prenda() != null) && documento.hoja() != null ? documento.hoja().texto("nombre") : documento.id();
        dibujo.drawString(font, nombre, 5, 4, Estilo.DORADO, false);
        dibujo.drawString(font, documento.archivo(), 11 + font.width(nombre), 4, Estilo.APAGADO, false);
        int x = rehacer.getX() + rehacer.getWidth() + 5;
        int cabe = problemas.getX() + (problemas.visible ? 0 : problemas.getWidth()) - x - 5;
        String estado = !noticia().isEmpty() ? noticia() : mandado != null ? "Guardando…"
                : !documento.existe() ? "Nuevo, sin guardar" : documento.sinGuardar() ? "Sin guardar" : "";
        dibujo.drawString(font, Estilo.recortar(font, estado, cabe), x, height - PIE + 7,
                noticia().isEmpty() ? Estilo.TENUE : colorDeLaNoticia(), false);
    }

    @Override
    public boolean keyPressed(int tecla, int codigo, int modificadores) {
        if (Screen.hasControlDown() && !Screen.hasAltDown()) {
            switch (tecla) {
                case GLFW.GLFW_KEY_S -> guardar();
                case GLFW.GLFW_KEY_Z -> pasar(Screen.hasShiftDown() ? documento::rehacer : documento::deshacer);
                case GLFW.GLFW_KEY_Y -> pasar(documento::rehacer);
                default -> {
                    return super.keyPressed(tecla, codigo, modificadores);
                }
            }
            return true;
        }
        return super.keyPressed(tecla, codigo, modificadores);
    }
}
