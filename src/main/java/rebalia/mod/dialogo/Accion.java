package rebalia.mod.dialogo;

/** Algo que pasa al hablar. Cada una es un archivo de «acciones». */
@FunctionalInterface
public interface Accion {
    void hacer(Contexto contexto);

    /** Lo que el jugador debe entregar para que pase, o null. Sin eso no pasa nada de su lista. */
    default Pedido pide() {
        return null;
    }

    /** Cuánto dinero le da al jugador que cuente para lo que le pueden pagar al día. */
    default long pagaConTope() {
        return 0;
    }
}
