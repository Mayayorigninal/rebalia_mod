package rebalia.mod.entidad;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Punto;
import rebalia.mod.datos.Ruta;
import rebalia.mod.poblacion.Vecino;
import rebalia.mod.rutina.Plan;
import rebalia.mod.rutina.Tramo;

/** Acomoda a un NPC en el lugar al que llegó: de pie, sentado o en su cama. */
final class Instalador {
    /** Si le falta más que esto, no caminó hasta aquí. Quien llega a un lugar lleno puede tener que ir hasta el otro lado. */
    private static final double LEJOS = 7;

    private final NpcEntity npc;
    private final Vecino vecino;
    private Punto lugar;
    /** Dónde se para. Casi siempre es su lugar; si ya había alguien, queda a un lado. */
    private Vec3 sitio;
    private float giro;
    private boolean acomodado = true;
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

    Vec3 sitio() {
        return mueble != null ? null : sitio;
    }

    void salir() {
        lugar = null;
        sitio = null;
        acomodado = true;
    }

    void instalar(Tramo tramo) {
        ServerLevel nivel = (ServerLevel) npc.level();
        Vec3 antes = tramo.destino().equals(lugar) ? sitio : null;
        lugar = tramo.destino();
        giro = Float.isNaN(lugar.mira()) ? Plan.giroAlLlegar(tramo) : lugar.mira();
        sitio = new Vec3(lugar.x(), Terreno.sueloCercano(nivel, lugar.x(), lugar.y(), lugar.z()), lugar.z());
        acomodado = true;
        boolean sentado = false;
        switch (tramo.actividad()) {
            case DORMIR -> {
                mueble = Acomodo.cama(nivel, sitio, this::estaLibre);
                if (mueble == null) {
                    pararse(antes);
                    acomodarseYa();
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
                } else {
                    pararse(antes);
                    if (sentado) {
                        acomodarseYa();
                    }
                }
            }
            default -> pararse(antes);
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

    /** Escoge dónde quedarse, sin encimarse en nadie, y camina los pocos pasos que le falten. */
    private void pararse(Vec3 antes) {
        if (antes != null && npc.distanceToSqr(antes) < 0.1 && !Huecos.hayAlguien(npc, vecino, antes.x, antes.y, antes.z)) {
            // Va a hacer otra cosa en el mismo lugar.
            sitio = antes;
        } else {
            sitio = Huecos.libre(npc, vecino, sitio);
        }
        acomodado = false;
        boolean cerca = npc.distanceToSqr(sitio) <= LEJOS * LEJOS;
        if (cerca && !Huecos.llega(npc, sitio.x, sitio.z) && !Huecos.hayAlguien(npc, vecino, npc.getX(), npc.getY(), npc.getZ())) {
            // Hay algo en medio: mejor aquí que de un brinco.
            sitio = npc.position();
        }
        if (!cerca || !Huecos.llega(npc, sitio.x, sitio.z)) {
            acomodarseYa();
        } else {
            acomodarse(1);
        }
    }

    /** Da un paso hacia su sitio. */
    void acomodarse(int ticks) {
        if (acomodado) {
            return;
        }
        double dx = sitio.x - npc.getX();
        double dz = sitio.z - npc.getZ();
        double falta = Math.hypot(dx, dz);
        double paso = vecino.ficha().velocidad() * ticks;
        if (falta <= paso) {
            npc.poner(sitio.x, sitio.y, sitio.z, Mth.approachDegrees(npc.getYRot(), giro, 20 * ticks));
            acomodado = Math.abs(Mth.wrapDegrees(npc.getYRot() - giro)) < 1;
        } else {
            double x = npc.getX() + dx * paso / falta;
            double z = npc.getZ() + dz * paso / falta;
            npc.poner(x, Terreno.sueloCercano(npc.level(), x, sitio.y, z), z, Mth.approachDegrees(npc.getYRot(), Ruta.giro(dx, dz), 20 * ticks));
        }
    }

    /** Lo mismo, de una vez: acaba de aparecer, o ya no va a estar de pie. */
    void acomodarseYa() {
        if (!acomodado) {
            npc.poner(sitio.x, sitio.y, sitio.z, giro);
            acomodado = true;
        }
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
        boolean estabaDePie = mueble == null && npc.getPose() == Pose.STANDING && !npc.estaSentado();
        soltarMueble();
        npc.parar();
        if (lugar != null && !estabaDePie) {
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
