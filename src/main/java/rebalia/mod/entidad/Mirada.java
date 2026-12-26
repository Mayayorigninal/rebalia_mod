package rebalia.mod.entidad;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Faena;

/**
 * A dónde voltea un NPC: a quien le habla, a quien se le acerca y, de vez en cuando, a los lados. Corre solo en el
 * cliente: al servidor no le cuesta nada, por más gente que haya en la plaza.
 */
final class Mirada {
    private static final double ALCANCE = 5;
    private static final float GIRO_MAXIMO = 70;
    private static final float RAPIDEZ = 12;
    /** Ticks que mira a quien llega. Después solo voltea a verlo de vez en cuando, para que no incomode. */
    private static final int PRIMERA_MIRADA = 50;
    private static final int CADA_MIRADA = 160;
    private static final int DURA_LA_MIRADA = 35;
    private static final int CADA_VISTAZO = 70;

    private int cerca;

    void tick(NpcEntity npc) {
        if (npc.getPose() == Pose.SLEEPING) {
            npc.yHeadRot = npc.getYRot();
            return;
        }
        if (npc.animo() != Animo.TRANQUILO) {
            // Mira a donde dice el servidor.
            return;
        }
        float giro = 0;
        boolean concentrado = npc.actividad() == Actividad.COMER || npc.actividad() == Actividad.TRABAJAR
                && npc.faena() != Faena.VIGILAR && npc.faena() != Faena.ATENDER;
        float inclinacion = concentrado && npc.actividad() == Actividad.TRABAJAR ? 18 : 0;
        Entity aQuien = aQuien(npc);
        float hacia = aQuien == null ? 0 : hacia(npc, aQuien);
        // A quien está a su espalda no lo ve.
        if (aQuien != null && Math.abs(hacia) < GIRO_MAXIMO + 30) {
            double dx = aQuien.getX() - npc.getX();
            double dz = aQuien.getZ() - npc.getZ();
            double dy = aQuien.getEyeY() - npc.getEyeY();
            giro = Mth.clamp(hacia, -GIRO_MAXIMO, GIRO_MAXIMO);
            inclinacion = Mth.clamp((float) -(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG), -35, 35);
        } else if (!concentrado) {
            long azar = npc.presencia().azar(npc.presencia().reloj() / CADA_VISTAZO);
            // Dos de cada cinco veces voltea a un lado; las demás ve al frente.
            giro = azar % 5 < 2 ? azar / 5 % 91 - 45 : 0;
        }
        float actual = Mth.wrapDegrees(npc.yHeadRotO - npc.yBodyRot);
        npc.yHeadRot = npc.yBodyRot + Mth.approach(actual, giro, aQuien == null ? RAPIDEZ / 3 : RAPIDEZ);
        npc.setXRot(Mth.approach(npc.xRotO, inclinacion, RAPIDEZ));
    }

    private Entity aQuien(NpcEntity npc) {
        Entity conQuien = npc.presencia().conQuien();
        if (conQuien != null) {
            return conQuien;
        }
        Player jugador = npc.level().getNearestPlayer(npc, ALCANCE);
        cerca = jugador == null ? 0 : cerca + 1;
        return npc.atiende() || cerca < PRIMERA_MIRADA || cerca % CADA_MIRADA < DURA_LA_MIRADA ? jugador : null;
    }

    private static float hacia(NpcEntity npc, Entity otro) {
        double dx = otro.getX() - npc.getX();
        double dz = otro.getZ() - npc.getZ();
        return Mth.wrapDegrees((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90 - npc.yBodyRot);
    }
}
