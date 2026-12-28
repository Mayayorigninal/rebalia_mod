package rebalia.mod.dialogo;

import java.util.List;
import java.util.Map;

/**
 * Una conversación tal como está escrita. No cambia: si el archivo se edita mientras alguien habla, esa
 * charla termina con el texto que tenía.
 *
 * @param archivo   donde está escrita, para avisar de lo que esté mal
 * @param enChat    si se muestra en el chat y no en una ventana
 * @param entrada   por dónde empieza: gana la primera regla que se cumpla
 * @param menciones nombres de puntos, objetos y otros que usa
 */
public record Dialogo(String id, String archivo, boolean enChat, List<Regla> entrada, Map<String, Parte> partes,
                      Menciones menciones) implements Escrito {
    /** En «ir_a»: vuelve a elegir por dónde empezar. */
    public static final String INICIO = "inicio";

    /** En el diálogo de quienes tienen mente: lo que dicen cuando no quieren hablar con alguien. */
    public static final String OFENDIDO = "ofendido";

    public record Regla(Condicion si, String irA) {
    }

    /** Lo que el NPC dice de una vez, y lo que se le puede contestar. Sin opciones, ahí termina. */
    public record Parte(String nombre, List<Linea> lineas, List<Entrada> alEntrar, List<Opcion> opciones) {
    }

    /**
     * @param quien        id del NPC que la dice, o null si es el de siempre
     * @param como         un nombre cualquiera, para quien no es un NPC, o null
     * @param alternativas se dice una al azar
     * @param piezas       los momentos con los que quien tiene mente arma lo que dice, o vacía. Si hay alternativas, compiten con el primero
     */
    public record Linea(String quien, String como, Condicion si, List<String> alternativas, List<String> piezas) {
    }

    /** Lo que pasa al llegar a una parte, si se cumple. */
    public record Entrada(Condicion si, List<Accion> hacer) {
    }

    /**
     * @param texto  vacío si solo es para seguir
     * @param motivo por qué no se puede elegir cuando «si» no se cumple, o null para que no se vea
     * @param irA    null si ahí termina
     */
    public record Opcion(String texto, Condicion si, String motivo, List<Accion> hacer, String irA) {
    }
}
