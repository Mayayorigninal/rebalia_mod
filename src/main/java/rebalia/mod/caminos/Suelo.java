package rebalia.mod.caminos;

/** Lo que hay que saber del mundo para medir una calle. */
interface Suelo {
    /** La altura del suelo a un escalón o menos de «cerca», o NaN si no hay o si una persona no cabe ahí. */
    double altura(double x, double z, double cerca);

    /** El bloque que se pisa en ese lugar, como «minecraft:gravel». */
    String bloque(double x, double y, double z);

    /** Si está dentro de una casa o bajo un puente. Las hojas de los árboles no cuentan. */
    boolean cubierto(double x, double y, double z);

    /** Si se puede ir derecho entre dos lugares, de ida y de vuelta. */
    boolean seCamina(Trazo.Huella a, Trazo.Huella b);
}
