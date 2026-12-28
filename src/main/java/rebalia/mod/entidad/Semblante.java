package rebalia.mod.entidad;

import rebalia.mod.mente.Calendario;
import rebalia.mod.mente.Emocion;
import rebalia.mod.mente.Mente;

/** Lo que a alguien se le nota en la cara y en el cuerpo. Es lo único de su mente que llega a la computadora de los jugadores. */
public enum Semblante {
    NINGUNO, ALEGRIA, TRISTEZA, ENOJO, MIEDO, VERGUENZA;

    /** Con menos que esto, de 100, se lo guarda. */
    private static final double SE_NOTA = 30;

    static Semblante conNumero(int numero) {
        return numero >= 0 && numero < values().length ? values()[numero] : NINGUNO;
    }

    public static Semblante de(Mente mente, Calendario calendario) {
        var siente = mente.sentimiento(calendario);
        return siente == null || mente.intensidad(siente, calendario) < SE_NOTA ? NINGUNO : de(siente.emocion());
    }

    private static Semblante de(Emocion cual) {
        return switch (cual) {
            case ALEGRIA, GRATITUD, SATISFACCION, ADMIRACION, DIVERSION -> ALEGRIA;
            case TRISTEZA, SOLEDAD, PENA -> TRISTEZA;
            case ENOJO, INDIGNACION -> ENOJO;
            case MIEDO, DESCONFIANZA -> MIEDO;
            case CULPA, VERGUENZA -> VERGUENZA;
            case ALIVIO, RESPETO, SORPRESA -> NINGUNO;
        };
    }
}
