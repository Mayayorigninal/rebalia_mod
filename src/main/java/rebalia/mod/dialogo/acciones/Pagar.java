package rebalia.mod.dialogo.acciones;

import rebalia.mod.dialogo.Accion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;

/**
 * «pagar: 50», en monedas de tier 1. Cuenta para lo que los NPCs le pueden pagar al día; si ya no le toca tanto, la
 * opción sale bloqueada hasta mañana. Con «sin_tope: sí» no cuenta, que es para un premio de una sola vez.
 */
public record Pagar(long cantidad, boolean sinTope) implements Accion {
    public static Accion leer(Lectura lectura) {
        boolean sinTope = lectura.campos().siNo("sin_tope", false);
        return new Pagar(sinTope ? lectura.dinero("pagar") : lectura.pagoConTope("pagar"), sinTope);
    }

    @Override
    public void hacer(Contexto contexto) {
        contexto.pagar(cantidad, !sinTope);
    }

    @Override
    public long pagaConTope() {
        return sinTope ? 0 : cantidad;
    }
}
