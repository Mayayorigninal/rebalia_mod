package rebalia.mod.dialogo;

/** Una pregunta sobre el jugador, el NPC o el mundo. Cada una es un archivo de «condiciones». */
public interface Condicion {
    Condicion SIEMPRE = new Condicion() {
        @Override
        public boolean seCumple(Contexto contexto) {
            return true;
        }

        @Override
        public int peso() {
            return 0;
        }
    };

    boolean seCumple(Contexto contexto);

    /** Si pide que el NPC esté dormido. Solo con una regla así contesta alguien que duerme. */
    default boolean esParaDormidos() {
        return false;
    }

    /** Cuántas cosas pide a la vez. Entre dos frases que vienen al caso se dice la que pide más. */
    default int peso() {
        return 1;
    }
}
