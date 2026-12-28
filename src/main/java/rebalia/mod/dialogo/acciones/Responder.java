package rebalia.mod.dialogo.acciones;

import java.util.List;
import rebalia.mod.dialogo.Accion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.mente.Respuesta;

/** «responder: disculpa»: qué contesta el jugador a lo que le reclaman o le agradecen. De cómo lo tome sale lo que sigue. */
public record Responder(Respuesta cual) implements Accion {
    public static Accion leer(Lectura lectura) {
        List<String> escrita = lectura.unoDe("responder", Respuesta.nombres());
        return new Responder(escrita.isEmpty() ? null : Respuesta.conNombre(escrita.getFirst()));
    }

    @Override
    public void hacer(Contexto contexto) {
        if (contexto.hablando() != null) {
            contexto.hablando().responder(cual);
        }
    }
}
