package rebalia.mod.mente;

/**
 * Qué acciones se le pueden hacer a cada quien. Se pregunta al armar el menú y otra vez al recibir la que el jugador escogió.
 * Lo de pareja es solo entre adultos sin parentesco, y eso no lo cambia ningún archivo.
 */
public final class Permiso {
    /** No sale en el menú. */
    private static final String NO_SALE = "";
    private static final double SE_LLEVAN_MAL = -12;
    private static final double ANDA_MAL = 0;

    private Permiso() {
    }

    /** Lo que hay entre dos personas permite algo de pareja. Vale igual entre vecinos. */
    public static boolean puedeHaberAmor(Mente quien, String otra) {
        Lazo lazo = quien.lazos.get(otra);
        return quien.adulto && quien.romance && (lazo == null || lazo.es() == null || lazo.es() == Parentesco.PAREJA);
    }

    /** @return null si se puede; vacío si ni siquiera debe salir; o por qué no se puede todavía */
    public static String motivo(AccionDelMenu cual, Interior interior) {
        Mente suya = interior.mente();
        Lazo lazo = interior.lazo();
        if (cual.esDePareja() && !puedeHaberAmor(suya, interior.oyente())
                || !suya.adulto && cual.grupo() == AccionDelMenu.Grupo.CARINO && !lazo.esFamilia()) {
            return NO_SALE;
        }
        AccionDelMenu.Pide pide = cual.pide();
        // De quién es novio o novia todavía no lo sabe nadie: llega con la familia.
        if (pide.pareja() && lazo.es() != Parentesco.PAREJA || pide.novios() || cual.grupo() == AccionDelMenu.Grupo.FAMILIA && !lazo.esFamilia()
                || pide.mal() && lazo.carino() > SE_LLEVAN_MAL || pide.animo() && suya.animo(interior.pueblo().calendario()) > ANDA_MAL) {
            return NO_SALE;
        }
        return lazo.gusta() < pide.gusta() && lazo.es() != Parentesco.PAREJA ? "Todavía no hay esa confianza" : null;
    }

    static boolean puede(AccionDelMenu cual, Interior interior) {
        return motivo(cual, interior) == null;
    }
}
