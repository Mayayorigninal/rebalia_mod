package rebalia.mod.dialogo;

/** Una pregunta sobre el jugador, el NPC o el mundo. Cada una es un archivo de «condiciones». */
@FunctionalInterface
public interface Condicion {
    Condicion SIEMPRE = contexto -> true;

    boolean seCumple(Contexto contexto);

    /** Si pide que el NPC esté dormido. Solo con una regla así contesta alguien que duerme. */
    default boolean esParaDormidos() {
        return false;
    }
}
