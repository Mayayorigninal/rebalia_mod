package rebalia.mod.dialogo.condiciones;

import java.util.List;
import rebalia.mod.datos.Actividad;
import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;

/** «haciendo: trabajar», o varias en una lista: lo que el NPC hace en ese momento. De camino, está paseando. */
public record Haciendo(List<Actividad> cuales) implements Condicion {
    public static Condicion leer(Lectura lectura) {
        return new Haciendo(lectura.unoDe("haciendo", Actividad.nombres()).stream().map(Actividad::conNombre).toList());
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        return cuales.contains(contexto.haciendo());
    }

    @Override
    public boolean esParaDormidos() {
        return cuales.contains(Actividad.DORMIR);
    }
}
