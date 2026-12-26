package rebalia.mod.cliente.editor;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.apariencia.LectorDeApariencia;
import rebalia.mod.apariencia.Prenda;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.datos.EscritorDeApariencia;

/** Peinados completos, o armados por partes, y su color. */
final class Pelo extends Vestidor {
    /** La capa que se está eligiendo, o "" para ver peinados completos. */
    private String capa = "";
    private boolean delOtroGenero;

    Pelo(Editor editor) {
        super(editor);
    }

    @Override
    String nombre() {
        return "Pelo";
    }

    @Override
    boolean miraLaCara() {
        return true;
    }

    @Override
    void llenar(Panel panel) {
        Apariencia actual = sinSkin();
        avisarDeLaSkin(panel);
        color(panel, "Color", actual.colorPelo(), List.copyOf(LectorDeApariencia.PELO_NATURAL.values()), "pelo", "color");
        List<List<String>> peinados = peinados(actual.mujer());
        panel.agregar(pasar("Peinados", ""), pasar("Atrás", "atras"), pasar("Base", "base"),
                pasar("Flequillo", "flequillo"), pasar("Frente", "frente"), pasar("Extra", "extra"));
        if (!capa.isEmpty()) {
            porPartes(panel, actual);
            return;
        }
        panel.agregar(new Boton("De todos", () -> {
            delOtroGenero = !delOtroGenero;
            editor.rearmar();
        }).encendido(delOtroGenero).ayuda("También los peinados del otro género"),
                new Boton("Al azar", () -> poner(peinados.get(RandomGenerator.getDefault().nextInt(peinados.size())))));
        Prendas.llenar(panel, Galeria.Encuadre.CABEZA, Prendas.hay(List.of(Prenda.Tipo.PELO), actual.mujer(), delOtroGenero, ""),
                actual.pelo().isEmpty() ? "" : actual.pelo().getFirst(), una -> sinSombrero().conPelo(List.of(una.parte())),
                una -> cambiar(hoja -> ponerse(hoja, una.comoSeEscribe(), una.tipo(), actual.mujer())));
        panel.titulo("Del mod");
        panel.agregar(new Galeria<>(panel, Galeria.Encuadre.CABEZA, peinados, actual.pelo(), sinSombrero()::conPelo,
                capas -> capas.isEmpty() ? "Sin pelo" : capas.size() == 1 ? corto(capas.getFirst(), actual.mujer())
                        : capas.size() + " partes", this::poner));
    }

    private Boton pasar(String texto, String cual) {
        return Boton.justo(texto, () -> {
            capa = cual;
            editor.rearmar();
        }).encendido(capa.equals(cual));
    }

    private void poner(List<String> capas) {
        boolean mujer = actual().mujer();
        cambiar(hoja -> {
            hoja.quitar(ruta("skin"));
            EscritorDeApariencia.pelo(hoja, capas, mujer, catalogo());
        });
    }

    private List<List<String>> peinados(boolean mujer) {
        Set<List<String>> todos = new LinkedHashSet<>();
        todos.add(List.of());
        catalogo().peinados(mujer).forEach(uno -> todos.add(uno.capas()));
        if (delOtroGenero) {
            catalogo().peinados(!mujer).forEach(uno -> todos.add(uno.capas()));
        }
        return List.copyOf(todos);
    }

    /** Deja las otras capas como están y prueba cada opción de esta. */
    private void porPartes(Panel panel, Apariencia actual) {
        List<String> opciones = new ArrayList<>(List.of(""));
        opciones.addAll(catalogo().en("pelo/" + capa));
        String suya = actual.pelo().stream().filter(una -> una.startsWith("pelo/" + capa + "/")).findFirst().orElse("");
        if (actual.pelo().stream().anyMatch(una -> !una.startsWith("pelo/"))) {
            panel.nota("Ahora lleva un peinado completo. Al escoger una parte, se empieza uno nuevo.");
        }
        panel.agregar(new Galeria<>(panel, Galeria.Encuadre.CABEZA, opciones, suya, parte -> sinSombrero().conPelo(con(actual, parte)),
                parte -> parte.isEmpty() ? "Sin esta parte" : ultimo(parte), parte -> poner(con(actual, parte))));
    }

    private List<String> con(Apariencia actual, String parte) {
        List<String> capas = new ArrayList<>();
        for (String una : LectorDeApariencia.CAPAS) {
            if (una.equals(capa)) {
                if (!parte.isEmpty()) {
                    capas.add(parte);
                }
            } else {
                actual.pelo().stream().filter(otra -> otra.startsWith("pelo/" + una + "/")).forEach(capas::add);
            }
        }
        return capas;
    }
}
