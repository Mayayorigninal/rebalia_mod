package rebalia.mod.dialogo.condiciones;

import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.dialogo.Pedido;

/** «en_la_mano: "#minecraft:swords"»: que el jugador lo traiga en la mano, a la vista de todos. «algo» es lo que sea que se pueda regalar. */
public record EnLaMano(String objeto) implements Condicion {
    public static Condicion leer(Lectura lectura) {
        return new EnLaMano(lectura.campos().texto("en_la_mano", "").equals(Pedido.ALGO) ? Pedido.ALGO : lectura.objetoOEtiqueta("en_la_mano"));
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        return contexto.llevaEnLaMano(objeto);
    }
}
