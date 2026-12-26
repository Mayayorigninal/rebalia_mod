package rebalia.mod.dialogo;

/** Algo que alguien escribió en un archivo y que nombra cosas de otros. */
public interface Escrito {
    /** Dónde está escrito, para avisar de lo que esté mal. */
    String archivo();

    /** Los puntos, objetos, recuerdos y otros nombres que usa. */
    Menciones menciones();
}
