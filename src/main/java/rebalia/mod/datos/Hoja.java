package rebalia.mod.datos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import org.snakeyaml.engine.v2.api.DumpSettings;
import org.snakeyaml.engine.v2.api.StreamDataWriter;
import org.snakeyaml.engine.v2.common.Anchor;
import org.snakeyaml.engine.v2.common.FlowStyle;
import org.snakeyaml.engine.v2.common.ScalarStyle;
import org.snakeyaml.engine.v2.emitter.Emitter;
import org.snakeyaml.engine.v2.exceptions.YamlEngineException;
import org.snakeyaml.engine.v2.nodes.CollectionNode;
import org.snakeyaml.engine.v2.nodes.MappingNode;
import org.snakeyaml.engine.v2.nodes.Node;
import org.snakeyaml.engine.v2.nodes.NodeTuple;
import org.snakeyaml.engine.v2.nodes.ScalarNode;
import org.snakeyaml.engine.v2.nodes.SequenceNode;
import org.snakeyaml.engine.v2.nodes.Tag;
import org.snakeyaml.engine.v2.serializer.Serializer;

/**
 * Un archivo YAML que se cambia por partes, como lo hace el editor. Conserva los comentarios, el orden y las comillas de
 * quien lo escribió a mano.
 *
 * <p>Cada parte se señala con su ruta: el nombre de un campo o, en una lista, su número desde 0. Por ejemplo,
 * {@code "dialogo", "saludo", "opciones", 1, "texto"}.
 */
public final class Hoja {
    /** En qué orden van los campos de un NPC, para que un archivo hecho con el editor se lea como los escritos a mano. */
    private static final List<String> ORDEN = List.of("id", "nombre", "titulo", "tipo", "edad", "voz", "anhelo", "caracter", "valores", "fe", "devocion", "lazos", "platicar", "romance", "agenda", "vive", "trabaja", "lugares", "mano", "faena", "velocidad", "tienda",
            "mortal", "al_morir", "vida", "combate", "apariencia", "repertorio", "saludos", "frases", "charlas", "sustos", "mostrar",
            "entrada", "dialogo", "arma", "escudo", "armadura", "ataca", "si", "cuida", "cerrada", "tope", "vende", "compra", "de", "asunto",
            "texto", "hacer");
    /** Se escriben sin comillas porque no hay forma de confundirlos. */
    private static final Pattern PALABRAS = Pattern.compile("[\\p{L}\\d_][\\p{L}\\d_./-]*( [\\p{L}\\d_./-]+)*");
    private static final Pattern CON_DOS_PUNTOS = Pattern.compile("[\\w./-]+(:[\\w./-]+)+");
    private static final Pattern VACIO = Pattern.compile("null|~", Pattern.CASE_INSENSITIVE);
    /** Ocupa el lugar de «:» mientras se escribe el archivo. La librería le pondría comillas a «6:00» y no hacen falta. */
    private static final char DOS_PUNTOS = '\uE000';
    private static final DumpSettings ESTILO = DumpSettings.builder().setDumpComments(true).setIndicatorIndent(2)
            .setIndentWithIndicator(true).setWidth(Integer.MAX_VALUE).setSplitLines(false)
            .setAnchorGenerator(nodo -> nodo.getAnchor().orElseGet(() -> new Anchor("a" + System.identityHashCode(nodo)))).build();

    private final MappingNode raiz;

    /** @throws IllegalStateException si está mal escrito */
    public Hoja(String texto) {
        Node leida = texto.isBlank() ? null : arbol(texto);
        if (leida instanceof MappingNode mapa) {
            raiz = mapa;
        } else if (leida == null) {
            raiz = new MappingNode(Tag.MAP, new ArrayList<>(), FlowStyle.BLOCK);
        } else {
            throw new IllegalStateException("aquí van campos con nombre, como «nombre: valor»");
        }
    }

    private static Node arbol(String yaml) {
        try {
            Optional<Node> leido = LectorYaml.arbol("", yaml, true);
            return leido.orElse(null);
        } catch (YamlEngineException error) {
            throw new IllegalStateException("está mal escrito: " + error.getMessage(), error);
        }
    }

    // ---- Leer ----

    /** Lo que hay ahí, o null. */
    public Nodo nodo(Object... ruta) {
        Node cual = buscar(ruta, ruta.length);
        Nodo leido = cual == null ? null : LectorYaml.convertir(cual, problema -> { });
        return leido == null || leido.contenido() == null ? null : leido;
    }

    public boolean tiene(Object... ruta) {
        return nodo(ruta) != null;
    }

    /** Un texto suelto, o "" si no está o es otra cosa. */
    public String texto(Object... ruta) {
        Nodo leido = nodo(ruta);
        return leido != null && leido.esTexto() ? leido.texto() : "";
    }

    /** Un texto o una lista de textos. */
    public List<String> textos(Object... ruta) {
        Nodo leido = nodo(ruta);
        if (leido == null || leido.esMapa()) {
            return List.of();
        }
        return leido.esTexto() ? List.of(leido.texto()) : leido.lista().stream().filter(Nodo::esTexto).map(Nodo::texto).toList();
    }

    /** Los nombres de los campos de un mapa. */
    public List<String> claves(Object... ruta) {
        return buscar(ruta, ruta.length) instanceof MappingNode mapa
                ? mapa.getValue().stream().map(par -> nombre(par.getKeyNode())).toList() : List.of();
    }

    /** Cuántas cosas tiene una lista. Lo que se puede escribir sin lista, como una sola condición, cuenta como una. */
    public int cuantos(Object... ruta) {
        Node cual = buscar(ruta, ruta.length);
        return cual instanceof SequenceNode lista ? lista.getValue().size() : tiene(ruta) ? 1 : 0;
    }

    /** Esa parte, escrita en una sola línea. */
    public String enUnaLinea(Object... ruta) {
        Node cual = buscar(ruta, ruta.length);
        if (cual == null) {
            return "";
        }
        Node copia = arbol(escribir(cual));
        aplanar(copia);
        return escribir(copia).strip();
    }

    private static void aplanar(Node nodo) {
        sinComentarios(nodo);
        switch (nodo) {
            case MappingNode mapa -> {
                mapa.setFlowStyle(FlowStyle.FLOW);
                mapa.getValue().forEach(par -> {
                    aplanar(par.getKeyNode());
                    aplanar(par.getValueNode());
                });
            }
            case SequenceNode lista -> {
                lista.setFlowStyle(FlowStyle.FLOW);
                lista.getValue().forEach(Hoja::aplanar);
            }
            default -> { }
        }
    }

    private static void sinComentarios(Node nodo) {
        nodo.setBlockComments(null);
        nodo.setInLineComments(null);
        nodo.setEndComments(null);
    }

    // ---- Cambiar ----

    /** Escribe un texto, con comillas si le hacen falta. El que tiene varios renglones se escribe como tal, debajo de «|». */
    public void escribir(String texto, Object... ruta) {
        poner(texto.contains("\n") ? new ScalarNode(Tag.STR, texto, ScalarStyle.LITERAL) : arbol(citar(texto)), ruta);
    }

    /** Escribe ahí un trozo de YAML. Si faltan los campos que lo contienen, los crea. */
    public void poner(String yaml, Object... ruta) {
        poner(arbol(yaml), ruta);
    }

    private void poner(Node nuevo, Object... ruta) {
        if (nuevo == null) {
            throw new IllegalStateException("está vacío");
        }
        Node padre = raiz;
        for (int i = 0; i < ruta.length - 1; i++) {
            Node hijo = hijo(padre, ruta[i]);
            if (!(hijo instanceof CollectionNode<?>)) {
                hijo = new MappingNode(Tag.MAP, new ArrayList<>(), i == 0 ? FlowStyle.BLOCK : FlowStyle.FLOW);
                cambiarHijo(padre, ruta[i], hijo);
            }
            padre = hijo;
        }
        Object ultimo = ruta[ruta.length - 1];
        Node anterior = hijo(padre, ultimo);
        if (anterior != null) {
            nuevo.setBlockComments(anterior.getBlockComments());
            nuevo.setInLineComments(anterior.getInLineComments());
            nuevo.setEndComments(anterior.getEndComments());
        }
        cambiarHijo(padre, ultimo, nuevo);
    }

    /** Lo que había ahí pasa a ser un campo de un mapa: con «horas», «[…]» se vuelve «{horas: […]}». */
    public void envolver(String campo, Object... ruta) {
        Node actual = buscar(ruta, ruta.length);
        var mapa = new MappingNode(Tag.MAP, new ArrayList<>(List.of(new NodeTuple(arbol(citar(campo)), actual))), FlowStyle.BLOCK);
        cambiarHijo(buscar(ruta, ruta.length - 1), ruta[ruta.length - 1], mapa);
    }

    /** Agrega algo al final de una lista. Si había algo suelto en vez de una lista, se vuelve la primera. */
    public void agregar(String yaml, Object... ruta) {
        Node actual = buscar(ruta, ruta.length);
        if (!(actual instanceof SequenceNode)) {
            boolean habia = tiene(ruta);
            poner("- x", ruta);
            List<Node> lista = lista(ruta);
            lista.clear();
            if (habia) {
                lista.add(actual);
            }
        }
        Node nuevo = arbol(yaml);
        if (nuevo == null) {
            throw new IllegalStateException("está vacío");
        }
        lista(ruta).add(nuevo);
    }

    /** Borra esa parte. Lo que la contenía también se va, si se queda vacío. */
    public void quitar(Object... ruta) {
        Node padre = buscar(ruta, ruta.length - 1);
        Object ultimo = ruta[ruta.length - 1];
        boolean vacio = false;
        if (padre instanceof MappingNode mapa) {
            List<NodeTuple> quedan = new ArrayList<>(mapa.getValue());
            quedan.removeIf(par -> nombre(par.getKeyNode()).equals(ultimo));
            mapa.setValue(quedan);
            vacio = quedan.isEmpty();
        } else if (padre instanceof SequenceNode lista && ultimo instanceof Integer lugar && lugar < lista.getValue().size()) {
            lista.getValue().remove(lugar.intValue());
            vacio = lista.getValue().isEmpty();
        } else if (padre != null && ultimo.equals(0)) {
            // Estaba suelta, sin lista.
            vacio = true;
        }
        if (vacio && ruta.length > 1) {
            quitar(Arrays.copyOf(ruta, ruta.length - 1));
        }
    }

    /** Cambia de lugar algo de una lista. */
    public void mover(int de, int a, Object... ruta) {
        List<Node> lista = lista(ruta);
        if (a >= 0 && a < lista.size()) {
            lista.add(a, lista.remove(de));
        }
    }

    /** Le cambia el nombre a un campo, sin moverlo de lugar. */
    public void renombrar(String nuevo, Object... ruta) {
        if (buscar(ruta, ruta.length - 1) instanceof MappingNode mapa) {
            List<NodeTuple> pares = new ArrayList<>(mapa.getValue());
            pares.replaceAll(par -> nombre(par.getKeyNode()).equals(ruta[ruta.length - 1])
                    ? new NodeTuple(conComentariosDe(par.getKeyNode(), arbol(citar(nuevo))), par.getValueNode()) : par);
            mapa.setValue(pares);
        }
    }

    private static Node conComentariosDe(Node viejo, Node nuevo) {
        nuevo.setBlockComments(viejo.getBlockComments());
        nuevo.setInLineComments(viejo.getInLineComments());
        return nuevo;
    }

    // ---- Buscar ----

    private Node buscar(Object[] ruta, int largo) {
        Node actual = raiz;
        for (int i = 0; i < largo && actual != null; i++) {
            // Donde cabe una lista también se puede escribir una sola cosa, que es la número 0.
            actual = ruta[i].equals(0) && !(actual instanceof SequenceNode) ? actual : hijo(actual, ruta[i]);
        }
        return actual;
    }

    private static Node hijo(Node padre, Object cual) {
        if (padre instanceof MappingNode mapa) {
            return mapa.getValue().stream().filter(par -> nombre(par.getKeyNode()).equals(cual))
                    .map(NodeTuple::getValueNode).findFirst().orElse(null);
        }
        return padre instanceof SequenceNode lista && cual instanceof Integer lugar && lugar < lista.getValue().size()
                ? lista.getValue().get(lugar) : null;
    }

    private List<Node> lista(Object... ruta) {
        return buscar(ruta, ruta.length) instanceof SequenceNode lista ? lista.getValue() : Collections.emptyList();
    }

    private static String nombre(Node clave) {
        return clave instanceof ScalarNode escalar ? escalar.getValue() : "";
    }

    private void cambiarHijo(Node padre, Object cual, Node nuevo) {
        if (padre instanceof SequenceNode lista && cual instanceof Integer lugar) {
            lista.getValue().set(lugar, nuevo);
            return;
        }
        MappingNode mapa = (MappingNode) padre;
        List<NodeTuple> pares = new ArrayList<>(mapa.getValue());
        for (int i = 0; i < pares.size(); i++) {
            if (nombre(pares.get(i).getKeyNode()).equals(cual)) {
                pares.set(i, new NodeTuple(pares.get(i).getKeyNode(), nuevo));
                mapa.setValue(pares);
                return;
            }
        }
        pares.add(padre == raiz ? lugarEnElOrden(pares, cual) : pares.size(), new NodeTuple(arbol(citar(cual.toString())), nuevo));
        mapa.setValue(pares);
    }

    private static int lugarEnElOrden(List<NodeTuple> pares, Object cual) {
        int suyo = ORDEN.indexOf(cual);
        for (int i = 0; i < pares.size() && suyo >= 0; i++) {
            if (ORDEN.indexOf(nombre(pares.get(i).getKeyNode())) > suyo) {
                return i;
            }
        }
        return pares.size();
    }

    // ---- Escribir el archivo ----

    /** Un texto como se escribe en el archivo: con comillas solo si sin ellas querría decir otra cosa. */
    public static String citar(String texto) {
        if ((PALABRAS.matcher(texto).matches() || CON_DOS_PUNTOS.matcher(texto).matches()) && !VACIO.matcher(texto).matches()) {
            return texto;
        }
        var citado = new StringBuilder("\"");
        for (char letra : texto.toCharArray()) {
            switch (letra) {
                case '"' -> citado.append("\\\"");
                case '\\' -> citado.append("\\\\");
                case '\n' -> citado.append("\\n");
                case '\t' -> citado.append(' ');
                default -> citado.append(letra < ' ' ? "" : letra);
            }
        }
        return citado.append('"').toString();
    }

    public String texto() {
        return raiz.getValue().isEmpty() ? "" : escribir(raiz);
    }

    private static String escribir(Node nodo) {
        var salida = new StringBuilder();
        var escritor = new Serializer(ESTILO, new Emitter(ESTILO, new StreamDataWriter() {
            @Override
            public void write(String texto) {
                salida.append(texto);
            }

            @Override
            public void write(String texto, int desde, int cuantas) {
                salida.append(texto, desde, desde + cuantas);
            }
        }));
        escritor.emitStreamStart();
        escritor.serializeDocument(sinComillasDeMas(nodo, new IdentityHashMap<>()));
        escritor.emitStreamEnd();
        return salida.toString().replace(DOS_PUNTOS, ':').replaceAll("(?m)[ ]+$", "");
    }

    /**
     * Una copia en la que «6:00» y «minecraft:bread» llevan la marca que evita sus comillas. Lo que se repite con «&nombre» y
     * «*nombre» es el mismo nodo en varios lugares, y en la copia también.
     */
    private static Node sinComillasDeMas(Node nodo, Map<Node, Node> hechas) {
        Node hecha = hechas.get(nodo);
        if (hecha != null) {
            return hecha;
        }
        Node copia = switch (nodo) {
            case ScalarNode suelto when suelto.getScalarStyle() == ScalarStyle.PLAIN
                    && CON_DOS_PUNTOS.matcher(suelto.getValue()).matches() ->
                    new ScalarNode(Tag.STR, suelto.getValue().replace(':', DOS_PUNTOS), ScalarStyle.PLAIN);
            case MappingNode mapa -> new MappingNode(mapa.getTag(), new ArrayList<>(mapa.getValue().stream().map(par ->
                    new NodeTuple(sinComillasDeMas(par.getKeyNode(), hechas), sinComillasDeMas(par.getValueNode(), hechas)))
                    .toList()), mapa.getFlowStyle());
            case SequenceNode lista -> new SequenceNode(lista.getTag(), new ArrayList<>(lista.getValue().stream()
                    .map(uno -> sinComillasDeMas(uno, hechas)).toList()), lista.getFlowStyle());
            default -> nodo;
        };
        if (copia != nodo) {
            conComentariosDe(nodo, copia);
            copia.setEndComments(nodo.getEndComments());
            copia.setAnchor(nodo.getAnchor());
        }
        hechas.put(nodo, copia);
        return copia;
    }

    /** Si eso mismo se usa en otra parte del archivo, con «&nombre» y «*nombre»: cambiarlo ahí lo cambia en todas. */
    public boolean seRepite(Object... ruta) {
        Node cual = buscar(ruta, ruta.length);
        return cual != null && cual.getAnchor().isPresent();
    }
}
