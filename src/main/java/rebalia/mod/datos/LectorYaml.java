package rebalia.mod.datos;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import org.snakeyaml.engine.v2.api.LoadSettings;
import org.snakeyaml.engine.v2.composer.Composer;
import org.snakeyaml.engine.v2.exceptions.MarkedYamlEngineException;
import org.snakeyaml.engine.v2.exceptions.YamlEngineException;
import org.snakeyaml.engine.v2.nodes.MappingNode;
import org.snakeyaml.engine.v2.nodes.Node;
import org.snakeyaml.engine.v2.nodes.NodeTuple;
import org.snakeyaml.engine.v2.nodes.ScalarNode;
import org.snakeyaml.engine.v2.nodes.SequenceNode;
import org.snakeyaml.engine.v2.nodes.Tag;
import org.snakeyaml.engine.v2.parser.ParserImpl;
import org.snakeyaml.engine.v2.scanner.StreamReader;

/** Convierte un texto YAML en {@link Nodo}. Todo valor suelto se queda como texto: así «6:00» o «no» no cambian. */
public final class LectorYaml {
    private final String archivo;
    private final Consumer<Problema> problemas;

    private LectorYaml(String archivo, Consumer<Problema> problemas) {
        this.archivo = archivo;
        this.problemas = problemas;
    }

    /** Devuelve null si el archivo está vacío o no se puede leer; en ese caso ya avisó del problema. */
    public static Nodo leer(String archivo, String texto, Consumer<Problema> problemas) {
        return new LectorYaml(archivo, problemas).leer(texto);
    }

    /**
     * El árbol de un texto YAML. La librería trae «Compose» para esto, pero en un paquete que no comparte:
     * funciona al programar y falla con el mod instalado.
     */
    static Optional<Node> arbol(String archivo, String texto) {
        return arbol(archivo, texto, false);
    }

    static Optional<Node> arbol(String archivo, String texto, boolean conComentarios) {
        LoadSettings ajustes = LoadSettings.builder().setLabel(archivo).setParseComments(conComentarios).build();
        return new Composer(ajustes, new ParserImpl(ajustes, new StreamReader(ajustes, texto))).getSingleNode();
    }

    /** Lo mismo que {@link #leer}, de un árbol que ya se leyó. */
    static Nodo convertir(Node arbol, Consumer<Problema> problemas) {
        return new LectorYaml("", problemas).convertir(arbol);
    }

    private Nodo leer(String texto) {
        try {
            var raiz = arbol(archivo, texto);
            if (raiz.isEmpty()) {
                problemas.accept(new Problema(archivo, 0, "el archivo está vacío"));
                return null;
            }
            return convertir(raiz.get());
        } catch (MarkedYamlEngineException error) {
            int linea = error.getProblemMark().map(marca -> marca.getLine() + 1).orElse(0);
            String pista = texto.contains("\t") ? " Hay tabuladores: YAML solo acepta espacios." : "";
            problemas.accept(new Problema(archivo, linea,
                    "el YAML está mal escrito (" + error.getProblem() + ")." + pista));
        } catch (YamlEngineException error) {
            problemas.accept(new Problema(archivo, 0, "el YAML está mal escrito (" + error.getMessage() + ")"));
        }
        return null;
    }

    private Nodo convertir(Node nodo) {
        int linea = nodo.getStartMark().map(marca -> marca.getLine() + 1).orElse(0);
        if (nodo.isRecursive()) {
            problemas.accept(new Problema(archivo, linea, "este valor se contiene a sí mismo"));
            return new Nodo(null, linea);
        }
        return switch (nodo) {
            case ScalarNode suelto -> new Nodo(suelto.getTag().equals(Tag.NULL) ? null : suelto.getValue(), linea);
            case SequenceNode lista -> {
                List<Nodo> hijos = new ArrayList<>();
                for (Node hijo : lista.getValue()) {
                    hijos.add(convertir(hijo));
                }
                yield new Nodo(hijos, linea);
            }
            case MappingNode mapa -> new Nodo(convertirMapa(mapa), linea);
            default -> new Nodo(null, linea);
        };
    }

    private Map<String, Nodo> convertirMapa(MappingNode mapa) {
        Map<String, Nodo> hijos = new LinkedHashMap<>();
        for (NodeTuple par : mapa.getValue()) {
            int linea = par.getKeyNode().getStartMark().map(marca -> marca.getLine() + 1).orElse(0);
            if (!(par.getKeyNode() instanceof ScalarNode clave)) {
                problemas.accept(new Problema(archivo, linea, "el nombre de un campo debe ser un texto"));
                continue;
            }
            // La línea que se guarda es la del nombre del campo: es la que la persona busca.
            Nodo valor = new Nodo(convertir(par.getValueNode()).contenido(), linea);
            if (hijos.put(clave.getValue(), valor) != null) {
                problemas.accept(new Problema(archivo, linea, "«" + clave.getValue() + "» está repetido"));
            }
        }
        return hijos;
    }
}
