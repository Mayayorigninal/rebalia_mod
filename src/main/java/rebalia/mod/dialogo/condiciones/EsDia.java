package rebalia.mod.dialogo.condiciones;

import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.dialogo.Menciones;

/** «dia: mercado»: que hoy sea ese tipo de día, de los que están en dias/. */
public record EsDia(String dia) implements Condicion {
    public static Condicion leer(Lectura lectura) {
        return new EsDia(lectura.nombre("dia", Menciones.Tipo.DIA));
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        return contexto.esDia(dia);
    }
}
