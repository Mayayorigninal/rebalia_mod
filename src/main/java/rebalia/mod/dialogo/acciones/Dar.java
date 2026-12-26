package rebalia.mod.dialogo.acciones;

import rebalia.mod.dialogo.Accion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.dialogo.Menciones;

/** «dar: minecraft:bread», con «cantidad». El objeto se escribe como en /give, así que puede llevar nombre o encantos. */
public record Dar(String objeto, int cantidad) implements Accion {
    public static Accion leer(Lectura lectura) {
        lectura.noEsMoneda("dar", "pagar");
        return new Dar(lectura.nombre("dar", Menciones.Tipo.OBJETO), lectura.cantidad());
    }

    @Override
    public void hacer(Contexto contexto) {
        contexto.dar(objeto, cantidad);
    }
}
