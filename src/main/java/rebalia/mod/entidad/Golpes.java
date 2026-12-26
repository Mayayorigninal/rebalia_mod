package rebalia.mod.entidad;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import rebalia.mod.RebaliaMod;
import rebalia.mod.poblacion.Vecino;

/** Qué puede lastimar a un NPC y qué pasa cuando le pegan. */
final class Golpes {
    private static final int ENTRE_GOLPES = 10;

    private final NpcEntity npc;
    private final Vecino vecino;
    private int ultimo;

    Golpes(NpcEntity npc, Vecino vecino) {
        this.npc = npc;
        this.vecino = vecino;
    }

    /** Una caída o un río no matan a nadie: solo lo hace alguien, y solo a quien puede morir. */
    boolean loAguanta(DamageSource origen) {
        return !origen.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && (!vecino.ficha().vida().mortal() || origen.getEntity() == null || esSinQuerer(origen));
    }

    /** Un vecino que pelea junto a él no lo lastima, salvo que sea a él a quien ataca. */
    private boolean esSinQuerer(DamageSource origen) {
        return origen.getEntity() instanceof NpcEntity otro && otro.getTarget() != npc;
    }

    /** @param leDio si perdió vida */
    void recibir(DamageSource origen, boolean leDio) {
        LivingEntity quien = origen.getEntity() instanceof LivingEntity alguien && !esSinQuerer(origen) ? alguien : null;
        // Al que no muere también le duele: se ve el golpe, pero no pierde vida.
        boolean aguanto = !leDio && quien != null && !vecino.ficha().vida().mortal() && npc.tickCount - ultimo >= ENTRE_GOLPES;
        if (leDio) {
            vecino.ponerVida(npc.getHealth());
            // Sobre rieles casi no hay ticks completos, y sin ellos nunca se le pasaría el medio segundo en que nada lo lastima.
            npc.pedirTicksCompletos(npc.invulnerableTime);
        } else if (aguanto) {
            ultimo = npc.tickCount;
            npc.level().broadcastDamageEvent(npc, origen);
        }
        if (quien != null && npc.isAlive() && (leDio || aguanto)) {
            RebaliaMod.vigilancia().golpe(vecino, quien);
        }
    }

    /** Si nadie lo persigue, se le van cerrando las heridas. */
    void curarse() {
        if (npc.tickCount % 20 == 0 && npc.animo() == Animo.TRANQUILO && npc.getHealth() < npc.getMaxHealth()) {
            npc.setHealth(vecino.vida());
        }
    }
}
