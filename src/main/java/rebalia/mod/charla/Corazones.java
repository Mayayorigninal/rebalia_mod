package rebalia.mod.charla;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import rebalia.mod.Ajustes;
import rebalia.mod.mente.Interior;
import rebalia.mod.poblacion.Poblacion;
import rebalia.mod.poblacion.Vecino;

/**
 * Le dice a cada jugador qué tanto lo quieren los NPCs que tiene cerca, en pasos gruesos: nadie ve un número. La flecha sale
 * cuando ese aprecio sube o baja.
 */
public final class Corazones {
    private static final int CADA = 10;
    private static final double SE_VE = 24;
    /** Menos que esto, de 200, no merece una flecha. */
    private static final double SE_NOTA = 0.8;
    /** Pasos en que se llena, o se rompe. */
    public static final int PASOS = 10;

    /** @param cuerpo su número en el mundo; si reaparece es otro, y hay que volver a mandarlo */
    private record Ultimo(int cuerpo, double aprecio) {
    }

    private final Poblacion poblacion;
    private final Map<UUID, Map<String, Ultimo>> mandados = new HashMap<>();
    private int ticks;

    public Corazones(Poblacion poblacion) {
        this.poblacion = poblacion;
    }

    public void tick() {
        if (++ticks % CADA != 7 || !Ajustes.CORAZONES.get()) {
            return;
        }
        var jugadores = poblacion.servidor().getPlayerList().getPlayers();
        mandados.keySet().removeIf(uno -> poblacion.servidor().getPlayerList().getPlayer(uno) == null);
        for (ServerPlayer jugador : jugadores) {
            Map<String, Ultimo> suyos = mandados.computeIfAbsent(jugador.getUUID(), nuevo -> new HashMap<>());
            for (Vecino vecino : poblacion.vecinos()) {
                if (vecino.cuerpo() != null && vecino.cuerpo().level() == jugador.level() && vecino.cuerpo().distanceToSqr(jugador) < SE_VE * SE_VE) {
                    revisar(jugador, vecino, suyos);
                }
            }
        }
    }

    private void revisar(ServerPlayer jugador, Vecino vecino, Map<String, Ultimo> suyos) {
        Interior interior = poblacion.mentes().interior(vecino, jugador);
        if (interior == null) {
            return;
        }
        double ahora = interior.cuantoLoQuiere();
        Ultimo antes = suyos.get(vecino.ficha().id());
        int cuerpo = vecino.cuerpo().getId();
        boolean esOtro = antes == null || antes.cuerpo != cuerpo;
        if (!esOtro && Math.abs(ahora - antes.aprecio) < SE_NOTA) {
            return;
        }
        suyos.put(vecino.ficha().id(), new Ultimo(cuerpo, ahora));
        int flecha = antes == null || Math.abs(ahora - antes.aprecio) < SE_NOTA ? 0 : ahora > antes.aprecio ? 1 : -1;
        PacketDistributor.sendToPlayer(jugador, new Red.Corazon(cuerpo, (int) Math.round(ahora / 100 * PASOS), flecha));
    }
}
