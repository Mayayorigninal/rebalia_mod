package rebalia.mod.dialogo;

import java.util.ArrayList;
import java.util.List;
import rebalia.mod.mente.Perfil;

/**
 * Lo que un jugador y cada personaje se han dicho, para volver a leerlo. De cada quien se guarda lo último, y si entre todos
 * es mucho, se olvida lo de quien lleva más tiempo sin hablarle.
 */
public final class Historial {
    /** Entre todos los personajes. Va en el archivo del jugador, así que no puede crecer sin fin. */
    static final int EN_TOTAL = 1200;
    /** Un minuto, en ticks. */
    private static final long SEGUIDAS = 1200;

    /** Una frase como estaba escrita, para poder corregirla después. */
    public record Escrita(Origen origen, String texto) {
    }

    /**
     * @param quien    quién la dijo, o "" si fue el jugador o si es algo que pasó
     * @param hora     la del mundo, en ticks desde el primer día
     * @param partes   lo que se leyó. Si es algo que pasó, una sola
     * @param escritas de qué se armó; vacía si no se puede corregir
     * @param estaba   cómo se sentía al decirla y por qué dijo eso; ver {@link AlDecirlo}. Vacía si no se sabe
     */
    public record Linea(String quien, long hora, List<Parte> partes, List<Escrita> escritas, List<Perfil.Dato> estaba) {
        /** Lo que dijo el jugador, o algo que pasó. */
        public Linea(long hora, Parte unica) {
            this("", hora, List.of(unica), List.of(), List.of());
        }

        public boolean tiene(Parte.Clase clase) {
            return partes.stream().anyMatch(una -> una.clase() == clase);
        }
    }

    /**
     * @param clave quién es; si a alguien lo reemplaza otra persona, tiene otra
     */
    public record Personaje(String clave, String nombre, List<Linea> lineas) {
    }

    /** El último es con quien habló hace menos. */
    private final List<Personaje> todos;

    public Historial() {
        this(List.of());
    }

    public Historial(List<Personaje> guardados) {
        todos = new ArrayList<>(guardados);
    }

    /** Del que habló hace menos al que hace más. */
    public List<Personaje> todos() {
        return todos.reversed();
    }

    /** Como se guarda. */
    public List<Personaje> enOrden() {
        return List.copyOf(todos);
    }

    /** Null si nunca han hablado. */
    public Personaje con(String clave) {
        return todos.stream().filter(uno -> uno.clave.equals(clave)).findFirst().orElse(null);
    }

    /** Anota algo que pasó. Lo mismo varias veces seguidas, como golpes, es una sola línea. */
    public void ocurrio(String clave, String nombre, long hora, Parte que, int caben) {
        Personaje antes = con(clave);
        Linea ultima = antes == null ? null : antes.lineas.getLast();
        if (ultima == null || !ultima.partes.equals(List.of(que)) || hora - ultima.hora > SEGUIDAS) {
            anotar(clave, nombre, List.of(new Linea(hora, que)), caben);
        }
    }

    /** @param caben cuántas se guardan de cada personaje; con 0 no se guarda nada */
    public void anotar(String clave, String nombre, List<Linea> nuevas, int caben) {
        if (caben <= 0 || nuevas.isEmpty()) {
            return;
        }
        Personaje antes = con(clave);
        List<Linea> lineas = new ArrayList<>(antes == null ? List.of() : antes.lineas);
        lineas.addAll(nuevas);
        todos.remove(antes);
        todos.add(new Personaje(clave, nombre, List.copyOf(lineas.subList(Math.max(0, lineas.size() - caben), lineas.size()))));
        while (todos.size() > 1 && todos.stream().mapToInt(uno -> uno.lineas.size()).sum() > EN_TOTAL) {
            todos.removeFirst();
        }
    }
}
