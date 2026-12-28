package rebalia.mod.mente;

/**
 * Lo que una persona cree de un {@link Suceso}. Puede estar equivocada: de boca en boca se exagera, y a veces se culpa a quien
 * no fue.
 *
 * @param suceso su número
 * @param culpa  quién cree que lo hizo, o null si no sabe
 * @param grado  qué tan exagerado, de 0 a 3; 1 es como fue
 * @param de     quién se lo contó, o null
 * @param seguro de 0 a 100. Con menos de {@link #SE_CREE} no lo cree, pero recuerda quién se lo dijo
 * @param saltos por cuántas bocas pasó
 * @param cuando en ticks del pueblo, cuando lo supo
 */
public record Version(int suceso, String culpa, int grado, Vivencia.Via via, String de, double seguro, int saltos, long cuando) {
    static final double SE_CREE = 42;
    static final int MAS_EXAGERADO = 3;

    /** De quien estuvo ahí. */
    static Version propia(int suceso, String culpa, Vivencia.Via via, long cuando) {
        return new Version(suceso, culpa, 1, via, null, 100, 0, cuando);
    }

    public boolean laCree() {
        return seguro >= SE_CREE;
    }

    /** Si sirve para castigar a esa persona: solo cuenta quien vio que fue ella, nunca un chisme ni una sospecha. */
    public boolean acusa(String quien) {
        return via != Vivencia.Via.OIDO && seguro >= 100 && quien.equals(culpa);
    }

    /** Qué tan seguro está de quién fue. */
    double deQuien() {
        return culpa == null ? 0 : seguro;
    }

    /** Cuánto pesa lo que se vivió, lo que se vio y lo que se oyó. */
    double peso() {
        return switch (via) {
            case VIVIDO -> 1;
            case VISTO -> 0.8;
            case OIDO -> 0.5;
        } * (1 + 0.12 * (grado - 1)) * seguro / 100;
    }
}
