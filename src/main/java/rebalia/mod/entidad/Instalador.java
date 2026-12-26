package rebalia.mod.entidad;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Punto;
import rebalia.mod.poblacion.Vecino;
import rebalia.mod.rutina.Plan;
import rebalia.mod.rutina.Tramo;

/** Acomoda a un NPC en el lugar al que llegó: de pie, sentado o en su cama. */
final class Instalador {
    private final NpcEntity npc;
    private final Vecino vecino;
    private Punto lugar;
    private BlockPos mueble;
    /** Lo que lo sostiene: su cama, su asiento o el piso. */
    private BlockPos apoyo;
    private Block deQueEs;

    Instalador(NpcEntity npc, Vecino vecino) {
        this.npc = npc;
        this.vecino = vecino;
    }

    /** Dónde está instalado, o null si va de camino. */
    Punto lugar() {
        return lugar;
    }

    void salir() {
        lugar = null;
    }

    void instalar(Tramo tramo) {
        ServerLevel nivel = (ServerLevel) npc.level();
        lugar = tramo.destino();
        float giro = Float.isNaN(lugar.mira()) ? Plan.giroAlLlegar(tramo) : lugar.mira();
        Vec3 sitio = new Vec3(lugar.x(), Terreno.sueloCercano(nivel, lugar.x(), lugar.y(), lugar.z()), lugar.z());
        npc.poner(sitio.x, sitio.y, sitio.z, giro);
        boolean sentado = false;
        switch (tramo.actividad()) {
            case DORMIR -> {
                mueble = Acomodo.cama(nivel, sitio, this::estaLibre);
                if (mueble == null) {
                    npc.acostarEnElSuelo();
                } else {
                    npc.acostar(mueble, Acomodo.giroDeLaCama(nivel.getBlockState(mueble)));
                }
            }
            case SENTARSE, COMER -> {
                mueble = Acomodo.asiento(nivel, sitio, this::estaLibre);
                sentado = mueble != null || tramo.actividad() == Actividad.SENTARSE;
                if (mueble != null) {
                    sentarEn(mueble);
                }
            }
            default -> { }
        }
        if (mueble != null) {
            vecino.poblacion().ocupar(nivel, mueble, vecino);
        }
        apoyo = mueble != null ? mueble : BlockPos.containing(sitio.x, sitio.y - 0.01, sitio.z);
        deQueEs = nivel.getBlockState(apoyo).getBlock();
        npc.ponerActividad(tramo.actividad(), sentado);
        npc.tomar(tramo.actividad() == Actividad.DORMIR ? null : tramo.mano());
        npc.vestirArmadura(tramo.actividad() != Actividad.DORMIR);
    }

    /** Si le quitaron la cama o el piso, se vuelve a acomodar. */
    void revisar(Tramo tramo) {
        if (!npc.level().getBlockState(apoyo).is(deQueEs)) {
            levantar();
            instalar(tramo);
        }
    }

    private void sentarEn(BlockPos escalon) {
        float giro = Acomodo.giroDelAsiento(npc.level().getBlockState(escalon));
        // Un poco hacia adelante: atrás está el respaldo.
        double frenteX = -Mth.sin(giro * Mth.DEG_TO_RAD);
        double frenteZ = Mth.cos(giro * Mth.DEG_TO_RAD);
        npc.poner(escalon.getX() + 0.5 + frenteX * 0.15, escalon.getY() + 0.5,
                escalon.getZ() + 0.5 + frenteZ * 0.15, giro);
    }

    private boolean estaLibre(BlockPos cual) {
        return vecino.poblacion().estaLibre((ServerLevel) npc.level(), cual);
    }

    /** Lo pone de pie junto a su cama o asiento, listo para salir. */
    void levantar() {
        soltarMueble();
        npc.parar();
        if (lugar != null) {
            npc.poner(lugar.x(), Terreno.sueloCercano(npc.level(), lugar.x(), lugar.y(), lugar.z()), lugar.z(),
                    npc.getYRot());
        }
    }

    void soltarMueble() {
        if (mueble != null) {
            vecino.poblacion().desocupar((ServerLevel) npc.level(), mueble);
            mueble = null;
        }
    }
}
