package rebalia.mod.dialogo.acciones;

import rebalia.mod.dialogo.Accion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.dialogo.Menciones;
import rebalia.mod.dialogo.Misiones;
import rebalia.mod.dialogo.Misiones.Estado;

/**
 * «iniciar_mision», «completar_mision» y «reiniciar_mision»: el NPC lo recuerda y se lo avisa a FTB Quests, si está.
 * Iniciar una que ya completó la empieza de nuevo.
 */
public record CambiarMision(String mision, Estado estado) implements Accion {
    public static final String INICIAR = "iniciar_mision";
    public static final String COMPLETAR = "completar_mision";
    public static final String REINICIAR = "reiniciar_mision";

    public static Accion iniciar(Lectura lectura) {
        String mision = lectura.mision(INICIAR);
        lectura.menciones().agregar(Menciones.Tipo.INICIA, mision, lectura.campos().linea(INICIAR));
        return new CambiarMision(mision, Estado.ACTIVA);
    }

    public static Accion completar(Lectura lectura) {
        return new CambiarMision(lectura.mision(COMPLETAR), Estado.COMPLETADA);
    }

    public static Accion reiniciar(Lectura lectura) {
        return new CambiarMision(lectura.mision(REINICIAR), Estado.SIN_EMPEZAR);
    }

    @Override
    public void hacer(Contexto contexto) {
        Estado antes = Misiones.estado(contexto.memoria(), mision);
        if (Misiones.poner(contexto.memoria(), mision, estado, contexto.ahora())) {
            contexto.cambioDeMision(mision, antes, estado);
        }
    }
}
