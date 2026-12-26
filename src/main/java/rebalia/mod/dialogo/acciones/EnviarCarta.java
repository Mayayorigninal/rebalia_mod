package rebalia.mod.dialogo.acciones;

import rebalia.mod.dialogo.Accion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.dialogo.Menciones;

/** «enviar_carta: gracias»: el NPC le manda esa carta de cartas/. Con «en_dias» tarda esos días del juego en llegar. */
public record EnviarCarta(String carta, int dias) implements Accion {
    private static final int LO_MAS_QUE_TARDA = 365;

    public static Accion leer(Lectura lectura) {
        return new EnviarCarta(lectura.nombre("enviar_carta", Menciones.Tipo.CARTA),
                (int) lectura.campos().numero("en_dias", 0, 0, LO_MAS_QUE_TARDA));
    }

    @Override
    public void hacer(Contexto contexto) {
        contexto.enviarCarta(carta, dias);
    }
}
