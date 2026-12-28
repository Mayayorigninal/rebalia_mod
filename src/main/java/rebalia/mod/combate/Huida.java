package rebalia.mod.combate;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import rebalia.mod.entidad.Animo;
import rebalia.mod.entidad.NpcEntity;
import rebalia.mod.entidad.Suelto;

/** Corre lejos del peligro. Si no tiene por dónde, o ya está lejos, se agacha y espera a que pase. */
final class Huida extends Suelto {
    private static final double PASO = 1.35;
    private static final double A_SALVO = 12;
    private static final int DURA = 120;
    /** Ticks que se queda agachado antes de volver a intentar correr. */
    private static final int ESPERA = 30;
    private static final double SE_MUEVE = 0.001;

    /** De quién huye, o null si es de un ruido. */
    private Entity quien;
    private Vec3 de;
    private int falta = DURA;
    private int agachado;
    /** Sigue agachada aunque busque por dónde salir: solo se levanta cuando de verdad se mueve. */
    private boolean escondida;
    private boolean corria;

    /** @param seAgacha si antes que correr prefiere que no lo vean */
    Huida(NpcEntity npc, Entity quien, Vec3 de, boolean seAgacha) {
        super(npc);
        huirDe(quien, de);
        escondida = seAgacha;
        agachado = seAgacha ? DURA : 0;
    }

    /** Pasó algo más mientras corría. */
    void huirDe(Entity otro, Vec3 lugar) {
        quien = otro;
        de = lugar;
        falta = DURA;
    }

    @Override
    public Animo animo() {
        return escondida ? Animo.SE_ESCONDE : Animo.HUYE;
    }

    @Override
    public boolean tick() {
        if (quien != null && quien.isAlive() && quien.distanceToSqr(npc) < A_SALVO * A_SALVO) {
            de = quien.position();
            falta = Math.max(falta, DURA / 2);
        }
        if (--falta <= 0) {
            return false;
        }
        abrirPuertas();
        if (agachado > 0) {
            agachado--;
            return true;
        }
        if (vaEnCamino()) {
            if (npc.getDeltaMovement().horizontalDistanceSqr() > SE_MUEVE) {
                escondida = false;
            }
            return true;
        }
        boolean topo = corria && !llega();
        Vec3 lugar = npc.distanceToSqr(de) > A_SALVO * A_SALVO || topo ? null : porDonde();
        corria = lugar != null;
        if (lugar == null) {
            parar();
            agachado = ESPERA;
            escondida = true;
        } else {
            irA(lugar, PASO);
        }
        return true;
    }

    /** Primero lejos; si está en un cuarto, a la otra esquina. */
    private Vec3 porDonde() {
        Vec3 lejos = lejosDe(de, 12);
        return lejos != null ? lejos : lejosDe(de, 5);
    }
}
