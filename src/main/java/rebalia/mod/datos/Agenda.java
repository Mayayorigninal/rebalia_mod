package rebalia.mod.datos;

import java.util.List;

/**
 * Lo que alguien hace cada día. Se escribe una vez y la usan muchos NPCs.
 *
 * @param variacion hasta cuántos ticks después de la hora sale cada quien, para que no salgan todos juntos
 */
public record Agenda(String id, int variacion, List<Entrada> entradas) {

    /**
     * @param hora    ticks desde las 6:00
     * @param lugares nombres de puntos, o apodos que cada NPC define, como «casa»
     * @param mano    objeto que lleva mientras tanto, o null
     */
    public record Entrada(int hora, Actividad actividad, List<String> lugares, int pausaMinima, int pausaMaxima,
                          String mano, int linea) {
    }
}
