package rebalia.mod.dialogo.condiciones;

import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.dialogo.Menciones;

/** «sabe: golpe»: que el NPC haya visto, vivido u oído que el jugador hizo eso. */
public record Sabe(String hecho) implements Condicion {
    public static Condicion leer(Lectura lectura) {
        return new Sabe(lectura.nombre("sabe", Menciones.Tipo.HECHO));
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        var interior = contexto.interior();
        return interior != null && interior.sabe(hecho);
    }
}
