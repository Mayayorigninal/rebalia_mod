package rebalia.mod.datos;

import java.util.List;
import java.util.stream.Stream;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.dialogo.Dialogo;
import rebalia.mod.dialogo.Repertorio;
import rebalia.mod.mente.Alma;

/**
 * Un NPC tal como lo describe su archivo, con los lugares de su agenda ya cambiados por puntos del mapa.
 *
 * @param velocidad bloques por tick al caminar
 * @param mano      objeto que lleva cuando su agenda no dice otro, o null
 * @param jornada   lo que hace un día cualquiera
 * @param otras     lo que hace en días especiales; si tocan varios a la vez, gana el primero
 * @param dialogo   lo que dice al hablarle, o null si no contesta
 * @param repertorios lo que dice sin que le hablen: lo suyo, y lo que dicen todos
 * @param tienda     el nombre de la que atiende, «cajero», o null
 * @param combate    cómo pelea, o null si huye
 * @param alma       qué tanta mente tiene y cómo es
 */
public record Ficha(String id, String nombre, String titulo, String mundo, double velocidad, String mano,
                    Apariencia apariencia, Jornada jornada, List<Jornada> otras, Dialogo dialogo,
                    List<Repertorio> repertorios, String tienda, Vida vida, Combate combate, Alma alma) {
    /** En «mano», para que suelte lo que llevaba. */
    public static final String NADA = "nada";

    /**
     * Lo que hace de un amanecer al otro.
     *
     * @param dia       en qué tipo de día, o null si es la de siempre
     * @param variacion hasta cuántos ticks tarde puede salir para cada cosa
     * @param pasos     ordenados por hora; nunca está vacío
     */
    public record Jornada(Dia dia, int variacion, List<Paso> pasos) {
    }

    /**
     * @param puntos       nombres de puntos que existen en el mapa; más de uno solo al pasear
     * @param mano         objeto que lleva, o null
     * @param faena        cómo trabaja, si trabaja
     * @param haciendo     lo que se lee bajo su nombre mientras tanto, o null si se deduce
     * @param aunqueLlueva si sigue paseando bajo la lluvia
     */
    public record Paso(int hora, Actividad actividad, List<String> puntos, int pausaMinima, int pausaMaxima,
                       String mano, Faena faena, String haciendo, boolean aunqueLlueva) {
    }

    public List<Paso> pasos() {
        return jornada.pasos();
    }

    public Stream<Jornada> jornadas() {
        return Stream.concat(Stream.of(jornada), otras.stream());
    }

    /** Todo lo que hace alguna vez, contando los días especiales. */
    public Stream<Paso> todosLosPasos() {
        return jornadas().flatMap(una -> una.pasos().stream());
    }

    /** Lo que le toca hacer ese día. */
    public Jornada jornadaDe(long dia) {
        return otras.stream().filter(una -> una.dia().toca(dia, id)).findFirst().orElse(jornada);
    }
}
