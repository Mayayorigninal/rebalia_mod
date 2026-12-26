package rebalia.mod.dialogo.condiciones;

import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;

/** «en_la_mano: "#minecraft:swords"»: que el jugador lo traiga en la mano, a la vista de todos. */
public record EnLaMano(String objeto) implements Condicion {
    public static Condicion leer(Lectura lectura) {
        return new EnLaMano(lectura.objetoOEtiqueta("en_la_mano"));
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        return contexto.llevaEnLaMano(objeto);
    }
}
