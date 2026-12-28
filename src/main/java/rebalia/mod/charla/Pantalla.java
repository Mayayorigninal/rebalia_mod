package rebalia.mod.charla;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import rebalia.mod.dialogo.Conversacion;

/** Cómo ve una charla el jugador: en una ventana o en el chat. */
interface Pantalla {
    void mostrar(Conversacion.Turno turno);

    /** Lo que pasó de verdad, antes de lo que ahora le dicen. La ventana lo recibe en {@link RedDeVecinos.DeQuien}. */
    default void ocurrio(List<Component> que) {
    }

    /** Lo que el jugador acaba de elegir. */
    default void eligio(String texto) {
    }

    /** Una vez por tick. Devuelve true si ya no hay nada más que mostrar ni que contestar. */
    default boolean tick() {
        return false;
    }

    /** Si faltan frases por salir, las saca de una vez y devuelve true. */
    default boolean apurar() {
        return false;
    }

    void terminar(ServerPlayer jugador);
}
