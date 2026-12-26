package rebalia.mod.dialogo.condiciones;

import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;

/** «equipo: rojo»: el equipo del comando /team. */
public record Equipo(String nombre) implements Condicion {
    public static Condicion leer(Lectura lectura) {
        return new Equipo(lectura.campos().textoObligatorio("equipo"));
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        return nombre.equals(contexto.equipo());
    }
}
