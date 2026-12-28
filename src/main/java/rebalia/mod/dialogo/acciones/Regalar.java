package rebalia.mod.dialogo.acciones;

import rebalia.mod.dialogo.Accion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;

/** «regalar: sí»: el jugador le da uno de lo que trae en la mano. El NPC no da nada a cambio, solo lo recuerda. */
public record Regalar() implements Accion {
    public static Accion leer(Lectura lectura) {
        if (!lectura.campos().siNo("regalar", true)) {
            lectura.campos().error(lectura.campos().linea("regalar"), "«regalar» solo puede decir «sí». Si no debe regalar nada, quita la línea");
        }
        return new Regalar();
    }

    @Override
    public void hacer(Contexto contexto) {
        contexto.regalar();
    }
}
