package rebalia.mod.datos;

import java.util.List;

/**
 * Lo que alguien hace cada día. Se escribe una vez y la usan muchos NPCs.
 *
 * @param variacion hasta cuántos ticks después de la hora sale cada quien, para que no salgan todos juntos
 * @param otrosDias lo que cambia en días especiales, el más importante primero
 */
public record Agenda(String id, int variacion, List<Entrada> entradas, List<OtroDia> otrosDias) {

    /**
     * @param hora    ticks desde las 6:00
     * @param lugares nombres de puntos, o apodos que cada NPC define, como «casa»
     * @param mano    objeto que lleva mientras tanto, o null
     * @param faena   cómo trabaja, o null para que lo diga su ropa
     */
    public record Entrada(int hora, Actividad actividad, List<String> lugares, int pausaMinima, int pausaMaxima,
                          String mano, Faena faena, String haciendo, boolean aunqueLlueva, int linea) {
    }

    /**
     * @param dia   el nombre de un archivo de dias/
     * @param otra  el nombre de la agenda que sigue ese día, o null si las horas están aquí mismo
     * @param horas las suyas, si no sigue otra
     */
    public record OtroDia(String dia, String otra, List<Entrada> horas, int linea) {
    }
}
