package rebalia.mod.dialogo.condiciones;

import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;

/** «monedas: 50»: que el jugador pueda pagar esa cantidad, entre lo que lleva encima y lo que tiene en su cuenta. */
public record TieneMonedas(long minimo) implements Condicion {
    public static Condicion leer(Lectura lectura) {
        return new TieneMonedas(lectura.dinero("monedas"));
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        return contexto.monedas() >= minimo;
    }
}
