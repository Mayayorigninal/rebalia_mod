package rebalia.mod.mente;

import rebalia.mod.datos.Actividad;

/**
 * Un pedazo del día que alguien decide pasar distinto a su agenda.
 *
 * @param desde  hora del mundo, contada desde el primer día
 * @param punto  a dónde va; siempre es uno del mapa
 * @param motivo lo que se lee bajo su nombre mientras tanto, como «visitando a Marta»
 * @param con    la persona por la que va, o null
 * @param urgente si puede dejar su trabajo para hacerlo
 */
public record Cambio(long desde, long hasta, String punto, Actividad actividad, String motivo, String con, boolean urgente, Proposito que) {
    /** Si puede dejar eso para irse a otro lado. Dormir, nunca. */
    public static boolean seDeja(Actividad cual, boolean urgente) {
        return cual != Actividad.DORMIR && (urgente || cual != Actividad.TRABAJAR);
    }
}
