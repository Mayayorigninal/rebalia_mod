package rebalia.mod.dialogo.condiciones;

import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.dialogo.Menciones;

/** «logro: minecraft:story/mine_diamond»: que el jugador ya lo tenga. */
public record Logro(String nombre) implements Condicion {
    public static Condicion leer(Lectura lectura) {
        return new Logro(lectura.nombre("logro", Menciones.Tipo.LOGRO));
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        return contexto.tieneLogro(nombre);
    }
}
