package rebalia.mod.dialogo.acciones;

import rebalia.mod.dialogo.Accion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.dialogo.Menciones;

/** «sentir: disculpa»: el jugador le hizo eso al NPC. Los hechos están en mente/sucesos. Sin mente, no pasa nada. */
public record Sentir(String hecho) implements Accion {
    public static Accion leer(Lectura lectura) {
        return new Sentir(lectura.nombre("sentir", Menciones.Tipo.HECHO));
    }

    @Override
    public void hacer(Contexto contexto) {
        if (contexto.interior() != null) {
            contexto.interior().sentir(hecho);
            String hizo = contexto.interior().loQueHizo(hecho);
            if (hizo != null) {
                contexto.ocurrio(hizo);
            }
        }
    }
}
