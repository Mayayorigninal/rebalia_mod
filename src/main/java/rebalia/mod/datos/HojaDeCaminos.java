package rebalia.mod.datos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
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

    /** Quita un dato de un punto, como «sirve_para». Si solo queda «en», vuelve a quedar como «[x, y, z]». */
    public void quitarDato(String punto, String dato) {
        if (!(valor(seccion("puntos"), punto) instanceof MappingNode mapa) || valor(mapa, dato) == null) {
            return;
        }
        List<NodeTuple> pares = mapa.getValue();
        Node en = valor(mapa, "en");
        if (pares.size() == 2 && en != null) {
            cambiar(mapa, texto.substring(inicio(en), fin(en)));
            return;
        }
        int i = 0;
        while (i < pares.size() && !texto(pares.get(i).getKeyNode()).equals(dato)) {
            i++;
        }
        if (i >= pares.size()) {
            return;
        }
        if (mapa.getFlowStyle() == FlowStyle.FLOW) {
            if (i > 0) {
                texto = texto.substring(0, fin(pares.get(i - 1).getValueNode()))
                        + texto.substring(fin(pares.get(i).getValueNode()));
            } else {
                texto = texto.substring(0, inicio(pares.get(0).getKeyNode()))
                        + texto.substring(inicio(pares.get(1).getKeyNode()));
            }
        } else {
            var marca = pares.get(i).getKeyNode().getStartMark().orElseThrow();
            quitarLineas(marca.getLine(), ultimaLinea(marca.getLine(), marca.getColumn()));
        }
    }

    /**
     * Agrega un camino que pasa por esos puntos.
     *
     * @param ancho cuánto mide de orilla a orilla, o 0 si no se sabe
     */
    public void unir(List<String> puntos, double ancho) {
        agregar("caminos", "- " + camino(puntos, ancho));
    }

    private static String camino(List<String> puntos, double ancho) {
        String lista = "[" + String.join(", ", puntos) + "]";
        return ancho == 0 ? lista : "{por: " + lista + ", ancho: " + numero(ancho) + "}";
    }

    /**
     * Lo que iba derecho de un punto a otro ahora pasa por esos, con ese ancho.
     * No hace nada si en este archivo no están unidos.
     *
     * @param nuevos con los dos extremos
     * @param ancho  NaN para dejar el que tenía
     */
    public void cambiarTramo(List<String> nuevos, double ancho) {
        String desde = nuevos.getFirst();
        String hasta = nuevos.getLast();
        for (Node camino = tramoEntre(desde, hasta, nuevos, ancho); camino != null; camino = tramoEntre(desde, hasta, nuevos, ancho)) {
            exigirEnUnaLinea(camino, "ese camino");
            List<String> nombres = nombres(camino);
            double antes = ancho(camino);
            List<List<String>> partes = new ArrayList<>();
            int corte = 0;
            for (int i = 1; i < nombres.size(); i++) {
                boolean igual = nombres.get(i - 1).equals(desde) && nombres.get(i).equals(hasta);
                if (igual || nombres.get(i - 1).equals(hasta) && nombres.get(i).equals(desde)) {
                    partes.add(nombres.subList(corte, i));
                    partes.add(igual ? nuevos : nuevos.reversed());
                    corte = i;
                }
            }
            partes.add(nombres.subList(corte, nombres.size()));
            cambiarPorVarios(camino, partes, antes, Double.isNaN(ancho) ? antes : ancho);
        }
    }

    /** Las partes van una y una: lo que se queda como estaba y lo que cambia. Si miden lo mismo, siguen juntas. */
    private void cambiarPorVarios(Node camino, List<List<String>> partes, double antes, double ahora) {
        List<String> escritos = new ArrayList<>();
        if (antes == ahora) {
            List<String> junto = new ArrayList<>();
            partes.forEach(parte -> junto.addAll(junto.isEmpty() ? parte : parte.subList(1, parte.size())));
            escritos.add(camino(junto, ahora));
        } else {
            for (int i = 0; i < partes.size(); i++) {
                if (partes.get(i).size() > 1) {
                    escritos.add(camino(partes.get(i), i % 2 == 0 ? antes : ahora));
                }
            }
        }
        // El margen del guion, para que los demás queden alineados con él.
        String linea = lineas().get(camino.getStartMark().orElseThrow().getLine());
        String margen = linea.substring(0, linea.length() - linea.stripLeading().length());
        cambiar(camino, String.join("\n" + margen + "- ", escritos));
    }

    /** El primer camino en el que esos dos van seguidos y que todavía no es como se pide. */
    private Node tramoEntre(String desde, String hasta, List<String> nuevos, double ancho) {
        for (Node camino : caminos()) {
            List<String> nombres = nombres(camino);
            for (int i = 1; i < nombres.size(); i++) {
                boolean seguidos = nombres.get(i - 1).equals(desde) && nombres.get(i).equals(hasta)
                        || nombres.get(i - 1).equals(hasta) && nombres.get(i).equals(desde);
                if (seguidos && (nuevos.size() > 2 || !Double.isNaN(ancho) && ancho(camino) != ancho)) {
                    return camino;
                }
            }
        }
        return null;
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
                cambiar(camino, camino(quedan, ancho(camino)));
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
        return caminos().stream().filter(camino -> nombres(camino).contains(punto)).findFirst().orElse(null);
    }

    private List<Node> caminos() {
        return seccion("caminos") instanceof SequenceNode lista ? lista.getValue() : List.of();
    }

    private static double ancho(Node camino) {
        String escrito = texto(valor(camino, "ancho"));
        return escrito.isBlank() ? 0 : Double.parseDouble(escrito);
    }

    private static List<String> nombres(Node camino) {
        return (camino instanceof MappingNode ? valor(camino, "por") : camino) instanceof SequenceNode lista ? lista.getValue().stream().map(HojaDeCaminos::texto).toList() : List.of();
    }

    // ---- Dónde está cada cosa dentro del texto ----

    private static String texto(Node nodo) {
        return nodo instanceof ScalarNode escalar ? escalar.getValue() : "";
    }

    private Node seccion(String nombre) {
        try {
            return valor(LectorYaml.arbol("caminos", texto).orElse(null), nombre);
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
