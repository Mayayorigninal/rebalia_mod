package rebalia.mod.cliente.editor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import rebalia.mod.apariencia.Prenda;
import rebalia.mod.cliente.VentanaDeFrases;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Campo;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.datos.Hoja;
import rebalia.mod.datos.Indice;
import rebalia.mod.datos.Nombres;
import rebalia.mod.entidad.NpcEntity;

/** Todo lo que hay en el servidor, para abrirlo, copiarlo o crear algo nuevo. */
final class ListaDeNpcs extends PantallaDelEditor {
    private static final int ARRIBA = 52;
    private static final int PIE = 21;
    private static final int ANCHO_MAXIMO = 440;

    /** Una clase de archivo. */
    private enum Clase {
        NPCS("NPCs", "npcs", null, 24, ""),
        DIALOGOS("Diálogos", "dialogos", Indice::dialogos, 14, """
                dialogo:
                  saludo:
                    texto: ¡Hola, {jugador}!
                    opciones:
                      - {texto: Adiós., cerrar: sí}
                """),
        AGENDAS("Rutinas", "agendas", Indice::agendas, 14, """
                variacion: 10
                horas:
                  - {hora: 7:00, hacer: trabajar, en: trabajo}
                  - {hora: 21:00, hacer: dormir, en: cama}
                """),
        DIAS("Días", "dias", Indice::dias, 14, """
                # Sin «cada» ni «probabilidad», solo toca cuando se anuncia con /rebalia dia anunciar.
                nombre: ESCRITO
                cada: 7
                """),
        FRASES("Frases", "repertorios", Indice::repertorios, 14, """
                saludos:
                  - ¡Buenas!
                """),
        TIENDAS("Tiendas", "tiendas", Indice::tiendas, 14, """
                nombre: ESCRITO
                vende:
                  - {objeto: minecraft:bread, precio: 3}
                """),
        CARTAS("Cartas", "cartas", Indice::cartas, 14, """
                asunto: ESCRITO
                texto: ¡Hola, {jugador}!
                """),
        ROPA("Ropa", "prendas", null, 24, ""),
        APARIENCIAS("Apariencias", "apariencias", null, 24, """
                nombre: ESCRITO
                apariencia: {genero: mujer}
                """);

        private final String nombre;
        private final String carpeta;
        private final Function<Indice, List<Indice.Suelto>> cuales;
        private final int alto;
        private final String nuevo;

        Clase(String nombre, String carpeta, Function<Indice, List<Indice.Suelto>> cuales, int alto, String nuevo) {
            this.nombre = nombre;
            this.carpeta = carpeta;
            this.cuales = cuales;
            this.alto = alto;
            this.nuevo = nuevo;
        }
    }

    /** @param npc a quién se dibuja, o null si no se ve a nadie */
    private record Renglon(String archivo, String texto, String detalle, boolean mal, Indice.Persona npc) {
    }

    private Clase clase = Clase.NPCS;
    private String buscado = "";
    private Campo buscador;
    private List<Renglon> renglones = List.of();
    private double desplazo;
    private int izquierda;
    private int ancho;
    private final Map<Indice.Persona, NpcEntity> retratos = new HashMap<>();

    ListaDeNpcs() {
        super("NPCs del servidor", null);
    }

    @Override
    void alCambiarElIndice() {
        retratos.clear();
        buscar(buscado);
    }

    @Override
    protected void init() {
        ancho = Math.min(width - 8, ANCHO_MAXIMO);
        izquierda = (width - ancho) / 2;
        int x = izquierda;
        for (Clase una : Clase.values()) {
            var boton = Boton.justo(una.nombre, () -> {
                clase = una;
                desplazo = 0;
                rebuildWidgets();
            }).encendido(una == clase);
            boton.setPosition(x, 16);
            x += boton.getWidth() + 2;
            addRenderableWidget(boton);
        }
        var nuevo = Boton.justo(clase == Clase.NPCS ? "＋ NPC aquí" : clase == Clase.ROPA ? "＋ Subir" : "＋ Nuevo", this::nuevo).color(Estilo.DORADO);
        buscador = new Campo(buscado, "Buscar", texto -> {
            desplazo = 0;
            buscar(texto);
        }).ancho(ancho - nuevo.getWidth() - Estilo.ESPACIO);
        buscador.setPosition(izquierda, 34);
        nuevo.setPosition(izquierda + ancho - nuevo.getWidth(), 34);
        addRenderableWidget(buscador);
        addRenderableWidget(nuevo);
        setInitialFocus(buscador);
        var cerrar = Boton.justo("Cerrar", this::onClose);
        cerrar.setPosition(izquierda + ancho - cerrar.getWidth(), height - PIE + 3);
        addRenderableWidget(cerrar);
        var ultimas = Boton.justo("Últimas frases", () -> VentanaDeFrases.pedirUltimas(this)).color(Estilo.TENUE);
        ultimas.setPosition(cerrar.getX() - ultimas.getWidth() - Estilo.ESPACIO, height - PIE + 3);
        addRenderableWidget(ultimas);
        buscar(buscado);
    }

    private void buscar(String texto) {
        buscado = texto;
        List<Renglon> todos = switch (clase) {
            case NPCS -> Mostrador.indice().npcs().stream().map(npc -> new Renglon(npc.archivo(), npc.nombre(), npc.apariencia() == null
                    ? npc.archivo() + " está mal escrito" : npc.titulo().isEmpty() ? npc.id() : npc.titulo() + " · " + npc.id(),
                    npc.apariencia() == null, npc)).toList();
            case ROPA -> Mostrador.indice().prendas().stream().map(ListaDeNpcs::prenda).toList();
            case APARIENCIAS -> Mostrador.indice().apariencias().stream().map(una ->
                    new Renglon(una.archivo(), una.nombre(), una.id(), false, una)).toList();
            default -> clase.cuales.apply(Mostrador.indice()).stream().map(uno -> new Renglon(uno.archivo(), uno.id(),
                    cuantos(uno.usos()), false, null)).toList();
        };
        renglones = todos.stream().filter(uno -> Buscar.coincide(texto, uno.texto, uno.detalle, uno.archivo)).toList();
        desplazar(desplazo);
    }

    private static String cuantos(int usos) {
        return usos == 1 ? "lo usa 1 NPC" : "lo usan " + usos + " NPCs";
    }

    private static Renglon prenda(Prenda una) {
        String detalle = una.tipo().nombre() + (una.autor().isEmpty() ? "" : " de " + una.autor())
                + (una.etiquetas().isEmpty() ? "" : " · " + String.join(", ", una.etiquetas())) + " · " + cuantos(Prendas.usos(una));
        var puesta = Vestidor.probando(una.parte(), una.tipo(), una.delgada(), !una.genero().equals("hombre"));
        return new Renglon(una.archivo(), una.nombre(), detalle, false, new Indice.Persona(una.id(), una.archivo(), una.nombre(), "", puesta));
    }

    // ---- Crear ----

    private void nuevo() {
        if (clase == Clase.NPCS) {
            Preguntar.texto("Un NPC nuevo", "Aparece donde estás parado. Después eliges cómo se ve, qué hace y qué dice.", "", "Marta Olmo",
                    "Crear", nombre -> Mostrador.crear(nombre, ""));
            return;
        }
        if (clase == Clase.ROPA) {
            new SubirPrenda().abrir();
            return;
        }
        Clase suya = clase;
        Preguntar.texto(suya.nombre + ": uno nuevo", "Ponle un nombre corto, como «panaderia». Con él lo escogen los NPCs.", "", "panaderia",
                "Crear", escrito -> {
                    List<String> hay = suya == Clase.APARIENCIAS ? Mostrador.indice().apariencias().stream().map(Indice.Persona::id).toList()
                            : suya.cuales.apply(Mostrador.indice()).stream().map(Indice.Suelto::id).toList();
                    String id = Nombres.id(escrito, hay::contains);
                    minecraft.setScreen(new Editor(new Documento(suya.carpeta + "/" + id + ".yml", "",
                            suya.nuevo.replace("ESCRITO", Hoja.citar(escrito.strip()))), this));
                });
    }

    private void copiar(Indice.Persona npc) {
        Preguntar.texto("Copiar a " + npc.nombre(), "Será igual a " + npc.nombre() + ", en los mismos lugares. Ponle otro nombre.", "",
                "Marta Olmo", "Copiar", nombre -> Mostrador.crear(nombre, npc.archivo()));
    }

    // ---- La lista ----

    private int altoDeLaLista() {
        return height - ARRIBA - PIE;
    }

    private void desplazar(double cuanto) {
        desplazo = Math.clamp(cuanto, 0, Math.max(0, renglones.size() * clase.alto - altoDeLaLista()));
    }

    private int en(double x, double y) {
        if (x < izquierda || x >= izquierda + ancho || y < ARRIBA || y >= ARRIBA + altoDeLaLista()) {
            return -1;
        }
        int cual = (int) ((y - ARRIBA + desplazo) / clase.alto);
        return cual < renglones.size() ? cual : -1;
    }

    private boolean enCopiar(double x) {
        return clase == Clase.NPCS && x >= izquierda + ancho - anchoDeCopiar();
    }

    private int anchoDeCopiar() {
        return font.width("Copiar") + 12;
    }

    @Override
    public boolean mouseClicked(double x, double y, int boton) {
        int cual = en(x, y);
        if (cual < 0) {
            boolean hecho = super.mouseClicked(x, y, boton);
            if (!children().contains(getFocused())) {
                // Al cambiar de lista, el botón que se tocó ya no existe. Se sigue escribiendo en el buscador.
                setFocused(buscador);
            }
            return hecho;
        }
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
        Renglon elegido = renglones.get(cual);
        if (enCopiar(x) && !elegido.mal) {
            copiar(elegido.npc);
        } else {
            Mostrador.pedir(elegido.archivo);
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double deLado, double deAlto) {
        desplazar(desplazo - deAlto * 28);
        return true;
    }

    @Override
    public void render(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        super.render(dibujo, ratonX, ratonY, parcial);
        dibujo.drawString(font, title, izquierda, 4, Estilo.DORADO, false);
        dibujo.drawString(font, Estilo.recortar(font, noticia().isEmpty() ? renglones.size() + " de esta lista" : noticia(), ancho - 160),
                izquierda, height - PIE + 7, noticia().isEmpty() ? Estilo.APAGADO : colorDeLaNoticia(), false);
        int senalado = en(ratonX, ratonY);
        dibujo.enableScissor(izquierda, ARRIBA, izquierda + ancho, ARRIBA + altoDeLaLista());
        for (int i = (int) (desplazo / clase.alto); i < renglones.size(); i++) {
            int y = ARRIBA + i * clase.alto - (int) desplazo;
            if (y > ARRIBA + altoDeLaLista()) {
                break;
            }
            renglon(dibujo, renglones.get(i), y, i == senalado, ratonX);
        }
        dibujo.disableScissor();
        if (renglones.isEmpty()) {
            dibujo.drawString(font, buscado.isEmpty() ? "Todavía no hay nada aquí" : "No hay nada que se llame así", izquierda + 4,
                    ARRIBA + 4, Estilo.TENUE, false);
        }
    }

    private void renglon(GuiGraphics dibujo, Renglon uno, int y, boolean senalado, int ratonX) {
        dibujo.fill(izquierda, y, izquierda + ancho, y + clase.alto - 1, senalado ? 0xff_3a2d21 : Estilo.FONDO_DEL_PANEL);
        int x = izquierda + 5;
        if (uno.npc != null) {
            if (uno.npc.apariencia() != null) {
                NpcEntity npc = retratos.computeIfAbsent(uno.npc, quien -> NpcEntity.deAdorno(minecraft.level, quien.apariencia()));
                dibujo.enableScissor(x, y, x + 24, y + clase.alto - 1);
                Maniqui.dibujar(dibujo, npc, x + 12, y + 12, 60 / npc.getBbHeight(), 0.86f, 15);
                dibujo.disableScissor();
            }
            x += 30;
        }
        int derecha = izquierda + ancho - 5;
        if (clase == Clase.NPCS && senalado && !uno.mal) {
            derecha -= anchoDeCopiar();
            dibujo.drawString(font, "Copiar", derecha + 8, y + 8, enCopiar(ratonX) ? Estilo.DORADO : Estilo.TENUE, false);
        }
        int color = uno.mal ? Estilo.ERROR : Estilo.TEXTO;
        if (uno.npc != null) {
            dibujo.drawString(font, Estilo.recortar(font, uno.texto, derecha - x), x, y + 3, color, false);
            dibujo.drawString(font, Estilo.recortar(font, uno.detalle, derecha - x), x, y + 13, uno.mal ? Estilo.ERROR : Estilo.TENUE, false);
        } else {
            dibujo.drawString(font, uno.texto, x, y + 3, color, false);
            dibujo.drawString(font, uno.detalle, derecha - font.width(uno.detalle), y + 3, Estilo.TENUE, false);
        }
    }
}
