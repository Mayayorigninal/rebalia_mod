package rebalia.mod.entidad;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import rebalia.mod.datos.Actividad;

/**
 * Hace que los NPCs volteen a ver a quien se les acerca. Corre solo en el cliente:
 * al servidor no le cuesta nada, por más gente que haya en la plaza.
 */
final class Mirada {
    private static final double ALCANCE = 5;
    private static final float GIRO_MAXIMO = 70;
    private static final float RAPIDEZ = 12;

    private Mirada() {
    }

    static void tick(NpcEntity npc) {
        if (npc.getPose() == Pose.SLEEPING) {
            npc.yHeadRot = npc.getYRot();
            return;
        }
        float giro = 0;
        float inclinacion = npc.actividad() == Actividad.TRABAJAR ? 18 : 0;
        Player jugador = npc.level().getNearestPlayer(npc, ALCANCE);
        if (jugador != null) {
            double dx = jugador.getX() - npc.getX();
            double dz = jugador.getZ() - npc.getZ();
            double dy = jugador.getEyeY() - npc.getEyeY();
            float haciaJugador = Mth.wrapDegrees((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90 - npc.yBodyRot);
            // A quien está a su espalda no lo ve.
            if (Math.abs(haciaJugador) < GIRO_MAXIMO + 30) {
                giro = Mth.clamp(haciaJugador, -GIRO_MAXIMO, GIRO_MAXIMO);
                inclinacion = Mth.clamp((float) -(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG), -35, 35);
            }
        }
        float actual = Mth.wrapDegrees(npc.yHeadRotO - npc.yBodyRot);
        npc.yHeadRot = npc.yBodyRot + Mth.approach(actual, giro, RAPIDEZ);
        npc.setXRot(Mth.approach(npc.xRotO, inclinacion, RAPIDEZ));
    }
}
