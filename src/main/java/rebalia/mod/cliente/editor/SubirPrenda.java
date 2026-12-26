package rebalia.mod.cliente.editor;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.apariencia.Prenda;
import rebalia.mod.cliente.Partes;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Campo;
import rebalia.mod.cliente.piezas.Estilo;

/** Para subir ropa, un peinado o una skin al servidor: se elige el dibujo, se ve puesto y se le pone nombre. */
final class SubirPrenda extends Emergente {
    private static final int ANCHO = 330;
    private static final int ALTO = 178;
    private static final int LADO = 88;

    private Traer.Traido traido;
    /** El nombre con que se ve en esta computadora mientras se sube. */
    private String parte;
    private String nombre = "";
    private String etiquetas = "";
    private Prenda.Tipo tipo = Prenda.Tipo.ROPA;
    private String genero = Prenda.TODOS;
    private String estado = "";
    private boolean esError;
    private boolean subiendo;
    private Boton subir;
    private Maniqui maniqui;

    SubirPrenda() {
        super("Subir una prenda al servidor", ANCHO, ALTO);
    }

    /** Ya con ese dibujo, que alguien soltó en la ventana. */
    SubirPrenda con(Path ruta) {
        traer(ruta);
        return this;
    }

    @Override
    void llenar() {
        maniqui = new Maniqui(x + 6, y + 18, LADO, alto - 24, this::puesta);
        addRenderableWidget(maniqui);
        int izquierda = x + LADO + 11;
        var filas = new Panel(izquierda - 5, y + 13, x + ancho - izquierda + 5, alto - 18 - Estilo.ALTO);
        addRenderableWidget(filas);
        filas.agregar(new Boton("Elegir archivo…", () -> Traer.elegir(this::traer)).ayuda("También puedes arrastrarlo hasta aquí"),
                new Boton("Con un enlace", () -> Preguntar.texto("Con un enlace", "Uno que lleve directo a la imagen. Lo descarga tu computadora.",
                        "", "https://…", "Traer", enlace -> {
                            decir("Trayendo…", false);
                            Traer.deEnlace(enlace, this::llego);
                        })));
        filas.agregar(Letrero.largo(estado.isEmpty() ? "Un PNG de 64×64 con la forma de una skin de Minecraft." : estado, filas.libre(),
                esError ? Estilo.ERROR : Estilo.TENUE));
        filas.campo("Nombre", new Campo(nombre, "Vestido azul", texto -> nombre = texto));
        filas.campo("Es", tipo("Ropa", Prenda.Tipo.ROPA, "Va encima de la piel"),
                tipo("Pelo", Prenda.Tipo.PELO, "Si solo tiene grises, toma el color de pelo de cada quien"),
                tipo("Skin", Prenda.Tipo.SKIN, "Una skin completa, con cara y todo"));
        filas.campo("Para", para("Todos", Prenda.TODOS), para("Mujer", "mujer"), para("Hombre", "hombre"));
        filas.campo("Etiquetas", new Campo(etiquetas, "fiesta, gala", texto -> etiquetas = texto)
                .ayuda("Separadas con comas. Sirven para encontrarla, y un NPC con «ropa: fiesta» usa cualquiera que la tenga"));
        filas.acomodar();

        int abajo = y + alto - Estilo.ALTO - 5;
        subir = Boton.justo("Subir", this::subir).color(Estilo.DORADO);
        subir.setPosition(x + ancho - 6 - subir.getWidth(), abajo);
        addRenderableWidget(subir);
        var cancelar = Boton.justo("Cancelar", this::onClose);
        cancelar.setPosition(subir.getX() - Estilo.ESPACIO - cancelar.getWidth(), abajo);
        addRenderableWidget(cancelar);
    }

    private Boton tipo(String texto, Prenda.Tipo cual, String ayuda) {
        return new Boton(texto, () -> {
            tipo = cual;
            rebuildWidgets();
        }).encendido(tipo == cual).ayuda(ayuda);
    }

    private Boton para(String texto, String cual) {
        return new Boton(texto, () -> {
            genero = cual;
            rebuildWidgets();
        }).encendido(genero.equals(cual));
    }

    private Apariencia puesta() {
        boolean delgada = traido != null && traido.dibujo().delgado();
        return Vestidor.probando(parte, tipo, delgada, !genero.equals("hombre"));
    }

    // ---- Traer y subir ----

    @Override
    public void onFilesDrop(List<Path> rutas) {
        traer(rutas.getFirst());
    }

    private void traer(Path ruta) {
        decir("Trayendo…", false);
        Traer.deArchivo(ruta, this::llego);
    }

    private void llego(Traer.Traido nuevo) {
        if (nuevo.dibujo() == null) {
            decir("No sirve: " + nuevo.error(), true);
            return;
        }
        traido = nuevo;
        parte = Partes.deAqui(nuevo.dibujo());
        tipo = nuevo.dibujo().tapaLaCara() ? Prenda.Tipo.SKIN : nuevo.dibujo().soloCabeza() ? Prenda.Tipo.PELO : Prenda.Tipo.ROPA;
        if (nombre.isBlank()) {
            String limpio = nuevo.nombre().replaceAll("[_-]+", " ").strip();
            nombre = limpio.isEmpty() ? "" : limpio.substring(0, 1).toUpperCase() + limpio.substring(1);
        }
        decir("", false);
    }

    private void subir() {
        subiendo = true;
        decir("Subiendo…", false);
        Mostrador.subir(nombre.strip(), tipo, genero, Arrays.stream(etiquetas.split(",")).map(String::strip)
                .filter(una -> !una.isEmpty()).toList(), traido.png());
    }

    /** El servidor no la quiso. */
    void fallo(String porque) {
        subiendo = false;
        decir(porque, true);
    }

    private void decir(String texto, boolean malo) {
        estado = texto;
        esError = malo;
        if (minecraft != null) {
            rebuildWidgets();
        }
    }

    @Override
    public void tick() {
        maniqui.tick();
    }

    @Override
    public void render(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        subir.active = traido != null && !nombre.isBlank() && !subiendo;
        super.render(dibujo, ratonX, ratonY, parcial);
    }
}
