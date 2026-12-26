package rebalia.mod.cliente.editor;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.client.gui.components.AbstractWidget;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Hoja;
import rebalia.mod.datos.Indice;
import rebalia.mod.datos.Nodo;

/** Qué hace a cada hora y dónde. En un NPC puede ser una agenda compartida, con sus propios lugares. */
final class Rutina extends Pestana {
    private static final String AGENDA = "agenda";
    private static final String PROPIA = "";
    private static final String AQUI = "\u0000aqui";
    private static final List<Escoger.Opcion> ACTIVIDADES = List.of(
            new Escoger.Opcion("esperar", "Esperar", "de pie"),
            new Escoger.Opcion("trabajar", "Trabajar", "de pie, en su oficio"),
            new Escoger.Opcion("pasear", "Pasear", "de un lugar a otro"),
            new Escoger.Opcion("sentarse", "Sentarse", "en el escalón más cercano"),
            new Escoger.Opcion("comer", "Comer", "sentado, si hay dónde"),
            new Escoger.Opcion("dormir", "Dormir", "en la cama más cercana"));

    private int abierta = -1;

    Rutina(Editor editor) {
        super(editor);
    }

    @Override
    String nombre() {
        return "Rutina";
    }

    @Override
    void llenar(Panel panel) {
        if (!editor.esNpc()) {
            horas(panel, new Object[0]);
            return;
        }
        Nodo agenda = hoja().nodo(AGENDA);
        String compartida = hoja().texto(AGENDA);
        List<Escoger.Opcion> opciones = Listas.con(List.of(new Escoger.Opcion(PROPIA, "Solo suya", "")),
                Listas.compartidos(Mostrador.indice().agendas()));
        var selector = Selector.entre("Qué rutina sigue", compartida, opciones, elegida -> cambiar(hoja -> {
            if (elegida.equals(PROPIA)) {
                hoja.poner("- {hora: 6:00, hacer: esperar, en: " + unLugar() + "}", AGENDA);
            } else {
                hoja.escribir(elegida, AGENDA);
            }
        }));
        if (compartida.isEmpty()) {
            panel.campo("Rutina", selector);
            horas(panel, AGENDA);
        } else {
            Indice.Suelto suya = Mostrador.indice().agendas().stream().filter(una -> una.id().equals(compartida)).findFirst().orElse(null);
            panel.campo("Rutina", selector, Boton.justo("Abrir", () -> Mostrador.pedir(suya.archivo())).activo(suya != null)
                    .ayuda("Cambiar las horas para todos los que la siguen"));
        }
        lugares(panel, compartida, agenda);
    }

    private String unLugar() {
        return Listas.puntos().stream().findFirst().map(Escoger.Opcion::valor).orElse("plaza");
    }

    // ---- Horas ----

    private void horas(Panel panel, Object... raiz) {
        Nodo nodo = raiz.length == 0 ? null : hoja().nodo(raiz);
        Object[] ruta = nodo != null && nodo.esLista() ? raiz : mas(raiz, "horas");
        for (int i = 0; i < hoja().cuantos(ruta); i++) {
            hora(panel, i, ruta);
        }
        panel.agregar(new Boton("＋ Otra hora", () -> {
            int cuantas = hoja().cuantos(ruta);
            String donde = cuantas == 0 ? unLugar() : hoja().enUnaLinea(mas(ruta, cuantas - 1, "en"));
            cambiar(hoja -> hoja.agregar("{hora: 12:00, hacer: esperar, en: " + (donde.isEmpty() ? unLugar() : donde) + "}", ruta));
            editor.rearmarAlFinal();
        }));
        if (nodo == null || !nodo.esLista()) {
            panel.campo("Puede tardar", new Campo(hoja().texto(mas(raiz, "variacion")), "10", texto ->
                    escribir(texto, mas(raiz, "variacion"))).ayuda("Minutos del juego que cada quien puede salir tarde"));
        }
        panel.nota("Hace lo mismo desde esa hora hasta la siguiente. Se llega caminando por los caminos que se marcan con "
                + "/rebalia camino.");
    }

    private void hora(Panel panel, int cual, Object... ruta) {
        Object[] una = mas(ruta, cual);
        panel.abrirCaja();
        panel.agregar(new Campo(hoja().texto(mas(una, "hora")), "6:00", texto -> escribir(texto, mas(una, "hora"))).ancho(38)
                        .ayuda("Hora del juego, de 0:00 a 23:59"),
                Selector.entre("Qué hace", hoja().texto(mas(una, "hacer")), ACTIVIDADES, elegida ->
                        cambiar(hoja -> hoja.escribir(elegida, mas(una, "hacer")))),
                Boton.justo("…", () -> {
                    abierta = abierta == cual ? -1 : cual;
                    editor.rearmar();
                }).encendido(abierta == cual).ayuda("Lo que lleva en la mano y otros detalles"),
                Boton.justo("×", () -> cambiar(hoja -> hoja.quitar(una))).ayuda("Quitar esta hora"));
        List<String> lugares = hoja().textos(mas(una, "en"));
        boolean varios = hoja().nodo(mas(una, "en")) != null && hoja().nodo(mas(una, "en")).esLista();
        for (int i = 0; i < Math.max(1, lugares.size()); i++) {
            Object[] suyo = varios ? mas(una, "en", i) : mas(una, "en");
            AbstractWidget quitar = lugares.size() > 1 ? Boton.justo("×", () -> cambiar(hoja -> hoja.quitar(suyo))) : null;
            var lugar = lugar(i < lugares.size() ? lugares.get(i) : "", suyo);
            panel.agregar(Stream.of(new Letrero(i == 0 ? "en" : "y", 12, Estilo.TENUE), lugar, quitar).filter(pieza -> pieza != null)
                    .toArray(AbstractWidget[]::new));
        }
        boolean pasea = hoja().texto(mas(una, "hacer")).equals(Actividad.PASEAR.nombre());
        if (pasea) {
            panel.agregar(new Boton("＋ Otro lugar", () -> cambiar(hoja -> hoja.agregar(unLugar(), mas(una, "en")))));
        }
        if (abierta == cual) {
            String mano = hoja().texto(mas(una, "mano"));
            panel.campo("En la mano", Selector.de("Qué lleva a esta hora", mano, "Lo de siempre", () -> Listas.con(
                    List.of(new Escoger.Opcion("", "Lo de siempre", ""), new Escoger.Opcion("nada", "Nada", "")), Listas.objetos()), true,
                    elegida -> cambiar(hoja -> {
                        if (elegida.isEmpty()) {
                            hoja.quitar(mas(una, "mano"));
                        } else {
                            hoja.escribir(elegida, mas(una, "mano"));
                        }
                    })));
            if (pasea) {
                panel.campo("Se queda", new Campo(hoja().texto(mas(una, "pausa")), "10-40", texto -> escribir(texto, mas(una, "pausa")))
                        .ayuda("Segundos que se queda en cada lugar"));
            }
        }
        panel.cerrarCaja();
    }

    // ---- Lugares ----

    private Selector lugar(String actual, Object... ruta) {
        return Selector.de("En qué lugar", actual, "Escoger un lugar", () -> {
            List<Escoger.Opcion> propios = !editor.esNpc() ? List.of() : hoja().claves("lugares").stream()
                    .map(apodo -> new Escoger.Opcion(apodo, apodo, "es " + hoja().texto("lugares", apodo))).toList();
            return Listas.con(List.of(new Escoger.Opcion(AQUI, "＋ Aquí, donde estoy parado", "")), Listas.con(propios, Listas.puntos()));
        }, true, elegido -> {
            if (elegido.equals(AQUI)) {
                Preguntar.texto("Un lugar nuevo", "Queda donde estás parado, viendo hacia donde ves. Ponle un nombre sin espacios, "
                        + "como «casa_1_mesa».", "", "casa_1_mesa", "Crear", nombre -> {
                            Mostrador.marcarLugar(nombre);
                            cambiar(hoja -> hoja.escribir(nombre, ruta));
                        });
            } else {
                cambiar(hoja -> hoja.escribir(elegido, ruta));
            }
        });
    }

    /** Los apodos que la agenda usa, y cuál es el de este NPC. */
    private void lugares(Panel panel, String compartida, Nodo agenda) {
        Set<String> apodos = new LinkedHashSet<>();
        Mostrador.indice().agendas().stream().filter(una -> una.id().equals(compartida)).forEach(una -> apodos.addAll(una.apodos()));
        apodos.addAll(hoja().claves("lugares"));
        if (apodos.isEmpty()) {
            return;
        }
        panel.titulo("Sus lugares");
        if (agenda != null && agenda.esTexto()) {
            panel.nota("Esta rutina dice cosas como «mesa» o «cama». Aquí se elige cuál es la suya.");
        }
        for (String apodo : apodos) {
            panel.campo(apodo, lugar(hoja().texto("lugares", apodo), "lugares", apodo),
                    Boton.justo("×", () -> cambiar((Hoja hoja) -> hoja.quitar("lugares", apodo))).activo(hoja().tiene("lugares", apodo)));
        }
    }
}
