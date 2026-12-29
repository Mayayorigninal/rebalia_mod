package rebalia.mod.dialogo;

import java.util.List;

/** Una pregunta sobre el jugador, el NPC o el mundo. Cada una es un archivo de «condiciones». */
public interface Condicion {
    Condicion SIEMPRE = new Condicion() {
        @Override
        public boolean seCumple(Contexto contexto) {
            return true;
        }

        @Override
        public List<String> explicar(Contexto contexto) {
            return List.of();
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

    /** Lo que pide, con lo que vale ahora, para explicar por qué se dijo algo. */
    default List<String> explicar(Contexto contexto) {
        return List.of("algo más que pide su archivo");
    }

    /** La forma de hablar que pide, o "" si le da igual. */
    default String vozQuePide() {
        return "";
    }

    /** Cuántas cosas pide a la vez. Entre dos frases que vienen al caso se dice la que pide más. */
    default int peso() {
        return 1;
    }
}
