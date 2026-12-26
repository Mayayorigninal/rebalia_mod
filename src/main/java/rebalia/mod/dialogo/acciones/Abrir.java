package rebalia.mod.dialogo.acciones;

import rebalia.mod.dialogo.Accion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.dialogo.Menciones;

/** «abrir: tienda» la del NPC, «abrir: cajero» el banco, o «abrir:» y el nombre de otra tienda. Termina la charla. */
public record Abrir(String cual) implements Accion {
    public static Accion leer(Lectura lectura) {
        return new Abrir(lectura.nombre("abrir", Menciones.Tipo.TIENDA));
    }

    @Override
    public void hacer(Contexto contexto) {
        contexto.abrir(cual);
    }
}
