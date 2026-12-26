package rebalia.mod.datos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.snakeyaml.engine.v2.api.LoadSettings;
import org.snakeyaml.engine.v2.api.lowlevel.Compose;
import org.snakeyaml.engine.v2.common.FlowStyle;
import org.snakeyaml.engine.v2.exceptions.YamlEngineException;
import org.snakeyaml.engine.v2.nodes.CollectionNode;
import org.snakeyaml.engine.v2.nodes.MappingNode;
import org.snakeyaml.engine.v2.nodes.Node;
import org.snakeyaml.engine.v2.nodes.NodeTuple;
import org.snakeyaml.engine.v2.nodes.ScalarNode;
import org.snakeyaml.engine.v2.nodes.SequenceNode;

/**
 * Cambia el texto de un archivo de caminos/ sin tocar lo demás: los comentarios, el orden y los espacios
 * de quien lo escribió a mano se quedan igual.
 */
public final class HojaDeCaminos {
    private String texto;

    public HojaDeCaminos(String texto) {
        this.texto = texto.isEmpty() || texto.endsWith("\n") ? texto : texto + "\n";
    }

    public static HojaDeCaminos nueva(String mundo) {
        return new HojaDeCaminos("mundo: " + mundo + "\npuntos:\ncaminos:\n");
    }

    public String texto() {
        return texto;
    }

    /** Lo que está mal escrito, si algo lo está. Conviene revisarlo antes de guardar. */
    public List<Problema> problemas(String archivo) {
        List<Problema> problemas = new ArrayList<>();
        Nodo raiz = LectorYaml.leer(archivo, texto, problemas::add);
        if (raiz != null) {
            Archivos.mapa(archivo, raiz, problemas::add);
        }
        return problemas;
    }

    public String mundo() {
        String escrito = texto(seccion("mundo"));
        return escrito.isBlank() ? Archivos.MUNDO : escrito.strip();
    }

    public boolean tiene(String punto) {
        return valor(seccion("puntos"), punto) != null;
    }

    /** Agrega un punto en ese lugar, o lo mueve si ya existe. */
    public void ponerPunto(String punto, double x, double y, double z) {
        String en = String.format(Locale.ROOT, "[%s, %s, %s]", numero(x), numero(y), numero(z));
        Node actual = valor(seccion("puntos"), punto);
        if (actual == null) {
            agregar("puntos", punto + ": " + en);
        } else if (actual instanceof MappingNode) {
            ponerDato(punto, "en", en);
        } else {
            cambiar(actual, en);
        }
    }

    private static String numero(double valor) {
        double corto = Math.round(valor * 100) / 100.0;
        return corto == Math.rint(corto) ? Long.toString((long) corto) : Double.toString(corto);
    }

    /** Escribe un dato de un punto que ya existe, como «mira» o «estrecho». */
    public void ponerDato(String punto, String dato, String valor) {
        Node actual = valor(seccion("puntos"), punto);
        if (!(actual instanceof MappingNode mapa)) {
            // Solo tenía su posición.
            cambiar(actual, "{en: " + texto.substring(inicio(actual), fin(actual)) + ", " + dato + ": " + valor + "}");
            return;
        }
        Node anterior = valor(mapa, dato);
        if (anterior != null) {
            cambiar(anterior, valor);
        } else if (mapa.getFlowStyle() == FlowStyle.FLOW) {
            insertar(fin(mapa) - 1, ", " + dato + ": " + valor);
        } else {
            int margen = mapa.getStartMark().orElseThrow().getColumn();
            insertar(inicio(mapa), dato + ": " + valor + "\n" + " ".repeat(margen));
        }
    }

    /** Agrega un camino que pasa por esos puntos. */
    public void unir(List<String> puntos) {
        agregar("caminos", "- [" + String.join(", ", puntos) + "]");
    }

    /** Quita un punto. Los caminos que pasaban por él siguen de largo hasta el siguiente. */
    public void borrar(String punto) {
        for (Node camino = caminoCon(punto); camino != null; camino = caminoCon(punto)) {
            exigirEnUnaLinea(camino, "ese camino");
            List<String> quedan = new ArrayList<>();
            for (String nombre : nombres(camino)) {
                if (!nombre.equals(punto) && (quedan.isEmpty() || !quedan.getLast().equals(nombre))) {
                    quedan.add(nombre);
                }
            }
            if (quedan.size() > 1) {
                cambiar(camino, "[" + String.join(", ", quedan) + "]");
            } else {
                quitarLineas(camino.getStartMark().orElseThrow().getLine(), camino.getEndMark().orElseThrow().getLine());
            }
        }
        Node puntos = seccion("puntos");
        for (NodeTuple par : puntos instanceof MappingNode mapa ? mapa.getValue() : List.<NodeTuple>of()) {
            if (texto(par.getKeyNode()).equals(punto)) {
                exigirPorLineas(puntos, "puntos");
                var marca = par.getKeyNode().getStartMark().orElseThrow();
                quitarLineas(marca.getLine(), ultimaLinea(marca.getLine(), marca.getColumn()));
            }
        }
    }

    private Node caminoCon(String punto) {
        if (seccion("caminos") instanceof SequenceNode lista) {
            for (Node camino : lista.getValue()) {
                if (nombres(camino).contains(punto)) {
                    return camino;
                }
            }
        }
        return null;
    }

    private static List<String> nombres(Node camino) {
        return camino instanceof SequenceNode lista ? lista.getValue().stream().map(HojaDeCaminos::texto).toList() : List.of();
    }

    // ---- Dónde está cada cosa dentro del texto ----

    private static String texto(Node nodo) {
        return nodo instanceof ScalarNode escalar ? escalar.getValue() : "";
    }

    private Node seccion(String nombre) {
        try {
            return valor(new Compose(LoadSettings.builder().build()).composeString(texto).orElse(null), nombre);
        } catch (YamlEngineException error) {
            throw new IllegalStateException("El archivo de caminos está mal escrito. Corrígelo antes de seguir", error);
        }
    }

    private static Node valor(Node mapa, String clave) {
        if (mapa instanceof MappingNode pares) {
            for (NodeTuple par : pares.getValue()) {
                if (texto(par.getKeyNode()).equals(clave)) {
                    return par.getValueNode();
                }
            }
        }
        return null;
    }

    private static void exigirPorLineas(Node nodo, String cual) {
        if (nodo instanceof CollectionNode<?> grupo && grupo.getFlowStyle() == FlowStyle.FLOW) {
            throw new IllegalStateException("«" + cual + "» está entre llaves o corchetes. Pon cada elemento en su línea");
        }
    }

    private static void exigirEnUnaLinea(Node nodo, String cual) {
        if (nodo instanceof CollectionNode<?> grupo && grupo.getFlowStyle() != FlowStyle.FLOW) {
            throw new IllegalStateException("En la línea " + (nodo.getStartMark().orElseThrow().getLine() + 1) + ", escribe "
                    + cual + " entre corchetes, como «- [plaza, esquina]»");
        }
    }

    // Las marcas cuentan letras completas; un emoji ocupa dos lugares en un String de Java.
    private int inicio(Node nodo) {
        return texto.offsetByCodePoints(0, nodo.getStartMark().orElseThrow().getIndex());
    }

    private int fin(Node nodo) {
        return texto.offsetByCodePoints(0, nodo.getEndMark().orElseThrow().getIndex());
    }

    private void cambiar(Node viejo, String nuevo) {
        texto = texto.substring(0, inicio(viejo)) + nuevo + texto.substring(fin(viejo));
    }

    private void insertar(int lugar, String nuevo) {
        texto = texto.substring(0, lugar) + nuevo + texto.substring(lugar);
    }

    private void agregar(String nombre, String linea) {
        exigirPorLineas(seccion(nombre), nombre);
        List<String> lineas = lineas();
        int titulo = 0;
        while (titulo < lineas.size() && !lineas.get(titulo).startsWith(nombre + ":")) {
            titulo++;
        }
        if (titulo == lineas.size()) {
            lineas.add(nombre + ":");
        }
        int ultima = titulo;
        String margen = "  ";
        for (int i = titulo + 1; i < lineas.size() && esParteDeLaSeccion(lineas.get(i)); i++) {
            if (!lineas.get(i).isBlank() && !lineas.get(i).strip().startsWith("#")) {
                margen = ultima == titulo ? lineas.get(i).replaceFirst("\\S.*", "") : margen;
                ultima = i;
            }
        }
        lineas.add(ultima + 1, margen + linea);
        juntar(lineas);
    }

    private static boolean esParteDeLaSeccion(String linea) {
        return linea.isBlank() || linea.startsWith(" ") || linea.startsWith("#") || linea.startsWith("- ");
    }

    /** La última línea de lo que empieza en «primera»: todo lo que sigue con más sangría. */
    private int ultimaLinea(int primera, int columna) {
        List<String> lineas = lineas();
        int ultima = primera;
        for (int i = primera + 1; i < lineas.size(); i++) {
            String linea = lineas.get(i);
            if (!linea.isBlank()) {
                if (linea.length() - linea.stripLeading().length() <= columna) {
                    break;
                }
                ultima = i;
            }
        }
        return ultima;
    }

    private void quitarLineas(int primera, int ultima) {
        List<String> lineas = lineas();
        lineas.subList(primera, ultima + 1).clear();
        juntar(lineas);
    }

    private List<String> lineas() {
        List<String> lineas = new ArrayList<>(Arrays.asList(texto.split("\n", -1)));
        if (lineas.getLast().isEmpty()) {
            lineas.removeLast();
        }
        return lineas;
    }

    private void juntar(List<String> lineas) {
        texto = String.join("\n", lineas) + "\n";
    }
}
