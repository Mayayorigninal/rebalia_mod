package rebalia.mod.dialogo.acciones;

import rebalia.mod.dialogo.Accion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.dialogo.Pedido;

/** «quitar: minecraft:wheat», con «cantidad». Si el jugador no lo tiene, la opción sale bloqueada. */
public record Quitar(Pedido pide) implements Accion {
    public static Accion leer(Lectura lectura) {
        lectura.noEsMoneda("quitar", "cobrar");
        return new Quitar(new Pedido(lectura.objetoOEtiqueta("quitar"), lectura.cantidad()));
    }

    @Override
    public void hacer(Contexto contexto) {
        contexto.quitar(pide.objeto(), pide.cantidad());
    }
}
