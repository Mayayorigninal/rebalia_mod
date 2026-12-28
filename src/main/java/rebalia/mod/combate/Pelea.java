package rebalia.mod.combate;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.phys.Vec3;
import rebalia.mod.RebaliaMod;
import rebalia.mod.datos.Combate;
import rebalia.mod.entidad.Animo;
import rebalia.mod.entidad.NpcEntity;
import rebalia.mod.entidad.Suelto;

/** Pelea con lo que lleva: de cerca y cubriéndose, o de lejos con arco. Si el enemigo se aleja de su puesto, lo deja ir. */
final class Pelea extends Suelto {
    private static final double PASO = 1.15;
    private static final int ENTRE_GOLPES = 20;
    /** Baja el escudo unos ticks antes de golpear, para que se vea venir. */
    private static final int ESCUDO_ABAJO = 6;
    private static final double SE_CUBRE = 5;
    private static final int TENSAR = 20;
    private static final double TIRA_DESDE = 15;
    private static final double MUY_CERCA = 5;
    private static final double FUERZA_DEL_ARCO = 1.6;
    /** Ticks sin poder hacerle nada antes de rendirse. */
    private static final int PACIENCIA = 120;
    private static final int RESPIRO = 20;
    /** Lo que aguanta peleando quien no sabe. */
    private static final int SIN_SABER = 160;

    private final Combate combate;
    private LivingEntity enemigo;
    private Vec3 dondeEstaba;
    private int ticks;
    private int paraGolpear = 5;
    private int sinAlcanzarlo;
    private int respiro;

    Pelea(NpcEntity npc, LivingEntity enemigo) {
        super(npc);
        combate = Vigilancia.combateDe(vecino);
        npc.tomar(combate.arma());
        contra(enemigo);
    }

    /** Cambia de enemigo. */
    void contra(LivingEntity otro) {
        if (otro != enemigo) {
            enemigo = otro;
            dondeEstaba = null;
            sinAlcanzarlo = 0;
            respiro = 0;
            npc.setTarget(otro);
        }
    }

    LivingEntity enemigo() {
        return enemigo;
    }

    @Override
    public Animo animo() {
        return Animo.PELEA;
    }

    @Override
    public void terminar() {
        super.terminar();
        npc.stopUsingItem();
        npc.setTarget(null);
    }

    @Override
    public boolean tick() {
        ticks++;
        paraGolpear--;
        abrirPuertas();
        if (vecino.ficha().combate() == null && ticks > SIN_SABER) {
            return false;
        }
        if (enemigo != null && ticks % 10 == 0 && enemigo.isAlive() && !RebaliaMod.vigilancia().valeLaPena(vecino, enemigo)
                && RebaliaMod.vigilancia().seEscapo(vecino, enemigo) && npc.caminante().aparte() != this) {
            return true;
        }
        if (enemigo != null && !sigueSiendo()) {
            enemigo = null;
            npc.setTarget(null);
            npc.stopUsingItem();
            parar();
        }
        if (enemigo == null) {
            // Mira si queda alguien más antes de guardar el arma.
            LivingEntity otro = RebaliaMod.vigilancia().enemigoDe(vecino);
            if (otro == null) {
                return ++respiro < RESPIRO;
            }
            contra(otro);
        }
        mirar(enemigo);
        boolean loVe = npc.hasLineOfSight(enemigo);
        boolean puede = npc.getMainHandItem().getItem() instanceof ProjectileWeaponItem ? tirar(loVe) : golpear(loVe);
        sinAlcanzarlo = puede ? 0 : sinAlcanzarlo + 1;
        return true;
    }

    private boolean sigueSiendo() {
        if (!enemigo.isAlive() || enemigo.level() != npc.level()) {
            return false;
        }
        if (sinAlcanzarlo > PACIENCIA) {
            RebaliaMod.vigilancia().dejarEnPaz(vecino, enemigo);
            return false;
        }
        return ticks % 10 != 0 || RebaliaMod.vigilancia().valeLaPena(vecino, enemigo);
    }

    /** Devuelve si lo tiene al alcance. */
    private boolean golpear(boolean loVe) {
        boolean alcanza = loVe && npc.isWithinMeleeAttackRange(enemigo);
        if (alcanza) {
            parar();
        } else {
            seguirlo();
        }
        if (alcanza && paraGolpear <= 0) {
            npc.stopUsingItem();
            npc.voltear(enemigo.position(), 180);
            npc.swing(InteractionHand.MAIN_HAND);
            npc.doHurtTarget(enemigo);
            paraGolpear = ENTRE_GOLPES;
        } else if (combate.escudo()) {
            boolean leConviene = loVe && (npc.distanceToSqr(enemigo) < SE_CUBRE * SE_CUBRE || enemigo instanceof RangedAttackMob);
            cubrirse(leConviene && (!alcanza || paraGolpear > ESCUDO_ABAJO));
        }
        return alcanza;
    }

    private void cubrirse(boolean arriba) {
        if (arriba && !npc.isUsingItem()) {
            npc.startUsingItem(InteractionHand.OFF_HAND);
        } else if (!arriba) {
            npc.stopUsingItem();
        }
    }

    /** Devuelve si lo tiene a tiro. */
    private boolean tirar(boolean loVe) {
        double distancia = npc.distanceTo(enemigo);
        if (!loVe || distancia > TIRA_DESDE) {
            npc.stopUsingItem();
            seguirlo();
            return false;
        }
        dondeEstaba = null;
        if (distancia < MUY_CERCA && !vaEnCamino()) {
            Vec3 atras = lejosDe(enemigo.position(), 7);
            if (atras != null) {
                irA(atras, PASO);
            }
        } else if (distancia > MUY_CERCA + 2) {
            parar();
        }
        if (!npc.isUsingItem()) {
            if (paraGolpear <= 0) {
                npc.startUsingItem(InteractionHand.MAIN_HAND);
            }
        } else if (npc.getTicksUsingItem() >= TENSAR) {
            soltar();
        }
        return true;
    }

    private void soltar() {
        boolean ballesta = npc.getMainHandItem().getItem() instanceof CrossbowItem;
        npc.stopUsingItem();
        paraGolpear = ENTRE_GOLPES;
        var flecha = new Flecha(npc, enemigo);
        double dx = enemigo.getX() - npc.getX();
        double dy = enemigo.getY(1.0 / 3) - flecha.getY();
        double dz = enemigo.getZ() - npc.getZ();
        // Apunta un poco arriba, porque la flecha cae.
        flecha.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.2, dz, (float) FUERZA_DEL_ARCO, 4);
        npc.playSound(ballesta ? SoundEvents.CROSSBOW_SHOOT : SoundEvents.ARROW_SHOOT, 1, 0.9f + npc.getRandom().nextFloat() * 0.2f);
        npc.level().addFreshEntity(flecha);
    }

    private void seguirlo() {
        boolean semovio = dondeEstaba == null || dondeEstaba.distanceToSqr(enemigo.position()) > 1;
        if (!vaEnCamino() && ticks % 5 == 0 || semovio && ticks % 10 == 0) {
            dondeEstaba = enemigo.position();
            irA(dondeEstaba, PASO);
        }
    }
}
