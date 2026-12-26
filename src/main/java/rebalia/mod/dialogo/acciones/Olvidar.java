package rebalia.mod.dialogo.acciones;

import rebalia.mod.dialogo.Accion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.dialogo.Menciones;
import rebalia.mod.dialogo.Textos;

/** «olvidar: clave»: como si nunca se hubiera anotado. */
public record Olvidar(String clave, boolean deTodos) implements Accion {
    public static Accion leer(Lectura lectura) {
        return new Olvidar(lectura.clave("olvidar", Menciones.Tipo.LEE), lectura.esParaTodos());
    }

    @Override
    public void hacer(Contexto contexto) {
        (deTodos ? contexto.memoriaDeTodos() : contexto.memoria()).olvidar(Textos.clave(clave, contexto));
    }
}
