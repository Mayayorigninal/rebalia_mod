package rebalia.mod.dialogo.condiciones;

import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;

/** «no: {...}»: que no se cumpla. */
public record No(Condicion condicion) implements Condicion {
    public static Condicion leer(Lectura lectura) {
        if (lectura.campos().nodo("no") == null) {
            lectura.campos().error(lectura.campos().linea("no"), "«no» lleva dentro la condición que no se debe cumplir, "
                    + "como «no: {recuerda: algo}»");
        }
        return new No(lectura.condicion("no"));
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        return !condicion.seCumple(contexto);
    }
}
