package rebalia.mod.dialogo.condiciones;

import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;

/** «tiene: minecraft:bread», con «cantidad»: que el jugador lo lleve encima. Acepta una "#etiqueta". */
public record Tiene(String objeto, int cantidad) implements Condicion {
    public static Condicion leer(Lectura lectura) {
        return new Tiene(lectura.objetoOEtiqueta("tiene"), lectura.cantidad());
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        return contexto.cuantos(objeto) >= cantidad;
    }
}
