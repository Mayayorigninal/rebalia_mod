package rebalia.mod.cliente.editor;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.datos.Hoja;
import rebalia.mod.datos.Nodo;
import rebalia.mod.dialogo.Dialogo;

/** Las partes de un diálogo a la izquierda, y a la derecha lo que dice y se contesta en la que se eligió. */
final class Dialogos extends Pestana {
    static final String DIALOGO = "dialogo";
    static final String ENTRADA = "entrada";
    /** Un nombre que no puede tener ningún archivo. */
    private static final String PROPIO = "\u0000propio";
    private static final String NUEVO = """
            saludo:
              texto: ¡Hola, {jugador}!
              opciones:
                - {texto: Adiós., cerrar: sí}
            """;
    private String elegida = "";
    /** Si en vez de una parte se ven las reglas de por dónde empieza. */
    private boolean enEntrada;
    private final ParteDeDialogo parte;

    Dialogos(Editor editor) {
        super(editor);
        parte = new ParteDeDialogo(this);
    }

    @Override
    String nombre() {
        return "Diálogo";
    }

    /** Solo si el diálogo está en este archivo. */
    @Override
    boolean conColumna() {
        return hoja() != null && (!editor.esNpc() || !hoja().claves(DIALOGO).isEmpty());
    }

    List<String> partes() {
        return hoja().claves(DIALOGO);
    }

    void elegir(String cual) {
        elegida = cual;
        enEntrada = false;
        editor.rearmarDesdeArriba();
    }

    // ---- La columna ----

    @Override
    void llenarColumna(Panel columna) {
        columna.agregar(new Boton("Cómo empieza", () -> {
            enEntrada = true;
            editor.rearmarDesdeArriba();
        }).aLaIzquierda().encendido(enEntrada));
        columna.titulo("Partes");
        for (String una : partes()) {
            columna.agregar(new Boton(una, () -> elegir(una)).aLaIzquierda().encendido(!enEntrada && una.equals(elegida)));
        }
        columna.agregar(new Boton("＋ Parte", () -> nueva(null)));
    }

    /** @param alCrear qué hacer con su nombre, además de abrirla, o null */
    void nueva(Consumer<String> alCrear) {
        Preguntar.texto("Una parte nueva", "Ponle un nombre corto y sin espacios, como «precio». Los jugadores no lo ven.", "", "precio",
                "Crear", escrito -> {
                    String nombre = escrito.strip().replace(' ', '_');
                    if (!sirve(nombre)) {
                        return;
                    }
                    cambiar(hoja -> {
                        hoja.poner("texto: \"…\"", DIALOGO, nombre);
                        hoja.agregar("{texto: Adiós., cerrar: sí}", DIALOGO, nombre, "opciones");
                    });
                    if (alCrear == null) {
                        elegir(nombre);
                    } else {
                        alCrear.accept(nombre);
                    }
                });
    }

    private boolean sirve(String nombre) {
        if (!nombre.matches("[\\p{L}\\d_-]+") || nombre.equals(Dialogo.INICIO)) {
            editor.avisar("Una parte solo puede llevar letras, números y _, y no llamarse «inicio»", true);
            return false;
        }
        if (partes().contains(nombre)) {
            editor.avisar("Ya hay una parte que se llama «" + nombre + "»", true);
            return false;
        }
        return true;
    }

    // ---- Lo de la derecha ----

    @Override
    void llenar(Panel panel) {
        if (editor.esNpc()) {
            deQuien(panel);
        }
        if (!conColumna()) {
            return;
        }
        if (enEntrada) {
            entrada(panel);
            return;
        }
        if (!partes().contains(elegida)) {
            elegida = partes().isEmpty() ? "" : partes().getFirst();
        }
        if (elegida.isEmpty()) {
            panel.nota("Este diálogo está vacío. Agrega una parte a la izquierda.");
            return;
        }
        String nombre = elegida;
        panel.agregar(new Letrero(nombre, 0, Estilo.DORADO), Boton.justo("Renombrar", () -> renombrar(nombre)),
                Boton.justo("Borrar", () -> borrar(nombre)).color(Estilo.ERROR));
        if (hoja().seRepite(DIALOGO, nombre)) {
            panel.nota("Algo de esta parte se usa en otro lado del archivo. Lo que cambies aquí cambia ahí también.");
        }
        parte.llenar(panel, nombre);
    }

    private void deQuien(Panel panel) {
        Nodo suyo = hoja().nodo(DIALOGO);
        String actual = suyo == null ? "" : suyo.esTexto() ? suyo.texto() : PROPIO;
        List<Escoger.Opcion> opciones = Listas.con(List.of(new Escoger.Opcion("", "No habla", ""),
                new Escoger.Opcion(PROPIO, "Solo suyo", "")), Listas.compartidos(Mostrador.indice().dialogos()));
        var selector = Selector.entre("Qué diálogo tiene", actual, opciones, elegido -> {
            if (!elegido.equals(actual)) {
                cambiar(hoja -> usar(hoja, elegido));
                editor.reacomodar();
            }
        });
        var archivo = Mostrador.indice().dialogos().stream().filter(uno -> uno.id().equals(actual)).findFirst().orElse(null);
        if (suyo != null && suyo.esTexto()) {
            panel.campo("Diálogo", selector, Boton.justo("Abrir", () -> Mostrador.pedir(archivo.archivo())).activo(archivo != null)
                    .ayuda("Cambiarlo para todos los que lo usan"));
        } else {
            panel.campo("Diálogo", selector);
        }
        if (suyo == null) {
            panel.nota("Escoge «Solo suyo» para escribirle uno, o uno compartido para que varios digan lo mismo.");
        }
    }

    private static void usar(Hoja hoja, String elegido) {
        hoja.quitar(ENTRADA);
        hoja.quitar("mostrar");
        if (elegido.isEmpty()) {
            hoja.quitar(DIALOGO);
        } else if (elegido.equals(PROPIO)) {
            hoja.poner(NUEVO, DIALOGO);
        } else {
            hoja.escribir(elegido, DIALOGO);
        }
    }

    private void entrada(Panel panel) {
        panel.campo("Se lee en", Selector.entre("Dónde se lee", hoja().texto("mostrar").equals("chat") ? "chat" : "",
                List.of(new Escoger.Opcion("", "Una ventana", ""), new Escoger.Opcion("chat", "El chat", "")), elegido -> {
                    escribir(elegido, "mostrar");
                    editor.rearmar();
                }));
        panel.nota("Al hablarle, empieza por la primera regla que se cumpla. Sin reglas, empieza por la parte de más arriba.");
        int cuantas = hoja().cuantos(ENTRADA);
        for (int i = 0; i < cuantas; i++) {
            int cual = i;
            panel.abrirCaja();
            panel.agregar(new Letrero("Empieza en", 60, Estilo.TENUE), parte.destino(ENTRADA, cual, "ir_a"),
                    Boton.justo("↑", () -> cambiar(hoja -> hoja.mover(cual, cual - 1, ENTRADA))).activo(cual > 0),
                    Boton.justo("↓", () -> cambiar(hoja -> hoja.mover(cual, cual + 1, ENTRADA))).activo(cual < cuantas - 1),
                    Boton.justo("×", () -> cambiar(hoja -> hoja.quitar(ENTRADA, cual))));
            parte.formas().condiciones(panel, ENTRADA, cual, "si");
            panel.cerrarCaja();
        }
        String primera = partes().isEmpty() ? "saludo" : partes().getFirst();
        panel.agregar(new Boton("＋ Regla", () -> cambiar(hoja -> {
            // La última debe servir siempre; las nuevas van antes.
            if (cuantas == 0) {
                hoja.agregar("{ir_a: " + primera + "}", ENTRADA);
            }
            hoja.agregar("{si: {hora: 6:00-12:00}, ir_a: " + primera + "}", ENTRADA);
            int ultima = hoja.cuantos(ENTRADA) - 1;
            hoja.mover(ultima, Math.max(0, ultima - 1), ENTRADA);
        })));
    }

    // ---- Renombrar y borrar ----

    private void renombrar(String antes) {
        Preguntar.texto("Otro nombre", "También cambia en todo lo que lleva a esta parte.", antes, "precio", "Cambiar", escrito -> {
            String nuevo = escrito.strip().replace(' ', '_');
            if (!nuevo.equals(antes) && sirve(nuevo)) {
                cambiar(hoja -> {
                    paraCadaDestino(hoja, antes, ruta -> hoja.escribir(nuevo, ruta));
                    hoja.renombrar(nuevo, DIALOGO, antes);
                });
                elegida = nuevo;
            }
        });
    }

    private void borrar(String cual) {
        if (partes().size() == 1) {
            editor.avisar("Es la única parte. Para que no hable, escoge «No habla»", true);
            return;
        }
        cambiar(hoja -> {
            Set<Object[]> llevaban = new HashSet<>();
            paraCadaDestino(hoja, cual, llevaban::add);
            // Las opciones que llevaban aquí se quedan, y terminan la conversación. Las reglas de entrada se van.
            llevaban.stream().filter(ruta -> !ruta[0].equals(ENTRADA)).forEach(hoja::quitar);
            for (int i = hoja.cuantos(ENTRADA) - 1; i >= 0; i--) {
                if (hoja.texto(ENTRADA, i, "ir_a").equals(cual)) {
                    hoja.quitar(ENTRADA, i);
                }
            }
            hoja.quitar(DIALOGO, cual);
        });
    }

    private static void paraCadaDestino(Hoja hoja, String cual, Consumer<Object[]> hacer) {
        Consumer<Object[]> siEs = ruta -> {
            if (hoja.texto(ruta).equals(cual)) {
                hacer.accept(ruta);
            }
        };
        for (int i = 0; i < hoja.cuantos(ENTRADA); i++) {
            siEs.accept(new Object[] {ENTRADA, i, "ir_a"});
        }
        for (String una : hoja.claves(DIALOGO)) {
            siEs.accept(new Object[] {DIALOGO, una, "ir_a"});
            for (int i = 0; i < hoja.cuantos(DIALOGO, una, "opciones"); i++) {
                siEs.accept(new Object[] {DIALOGO, una, "opciones", i, "ir_a"});
            }
        }
    }
}
