package rebalia.mod.dialogo.acciones;

import rebalia.mod.dialogo.Accion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.dialogo.Pedido;

/** «cobrar: 50», en monedas de tier 1. Si al jugador no le alcanza, la opción sale bloqueada. */
public record Cobrar(Pedido pide) implements Accion {
    public static Accion leer(Lectura lectura) {
        return new Cobrar(new Pedido(Pedido.MONEDAS, (int) lectura.dinero("cobrar")));
    }

    @Override
    public void hacer(Contexto contexto) {
        contexto.cobrar(pide.cantidad());
    }
}
