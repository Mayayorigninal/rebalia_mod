package rebalia.mod.combate;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import rebalia.mod.Ajustes;

/** Los jugadores que les han pegado a los vecinos hace poco, y a quiénes se persigue por eso. */
final class Agravios {
    private static final int MINUTO = 20 * 60;

    /** Los golpes de un jugador en el último minuto. */
    private static final class Agravio {
        int golpes;
        long desde;
        /** Hasta cuándo lo persiguen, en ticks. */
        long hasta;
    }

    private final Map<UUID, Agravio> todos = new HashMap<>();

    void limpiar(long ahora) {
        todos.values().removeIf(uno -> uno.hasta < ahora && uno.desde + MINUTO < ahora);
    }

    boolean hay() {
        return !todos.isEmpty();
    }

    boolean loPersiguen(ServerPlayer jugador, long ahora) {
        Agravio suyo = todos.get(jugador.getUUID());
        return suyo != null && suyo.hasta > ahora && Ajustes.DEFIENDEN_DE_JUGADORES.get() && jugador.canBeSeenAsEnemy();
    }

    /** @param deUnaVez si es tan grave que no se le perdona ni la primera */
    void culpar(ServerPlayer jugador, boolean deUnaVez, long ahora) {
        Agravio suyo = todos.computeIfAbsent(jugador.getUUID(), nuevo -> new Agravio());
        if (suyo.desde + MINUTO < ahora) {
            suyo.golpes = 0;
            suyo.desde = ahora;
        }
        if (++suyo.golpes > Ajustes.GOLPES_PERDONADOS.get() || deUnaVez) {
            suyo.hasta = ahora + MINUTO;
        }
    }

    void provocar(ServerPlayer jugador, long ahora) {
        todos.computeIfAbsent(jugador.getUUID(), nuevo -> new Agravio()).hasta = ahora + MINUTO;
    }

    void perdonar(ServerPlayer jugador) {
        todos.remove(jugador.getUUID());
    }
}
