package rebalia.mod.dialogo.acciones;

import rebalia.mod.dialogo.Accion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;

/** «atacar: sí»: el NPC se lanza contra el jugador, y la charla se corta. Si no sabe pelear, huye. */
public record Atacar() implements Accion {
    public static Accion leer(Lectura lectura) {
        if (!lectura.campos().siNo("atacar", true)) {
            lectura.campos().error(lectura.campos().linea("atacar"), "«atacar» solo puede decir «sí». Si no debe atacar, quita la línea");
        }
        return new Atacar();
    }

    @Override
    public void hacer(Contexto contexto) {
        contexto.atacar();
    }
}
