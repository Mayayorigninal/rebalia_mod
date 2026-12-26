package rebalia.mod.entidad;

import net.minecraft.world.phys.Vec3;
import rebalia.mod.datos.Punto;
import rebalia.mod.poblacion.Poblacion;

/** Vuelve a su rutina: camina a donde le toca estar o, si queda lejos, a la esquina marcada más cercana. */
final class Regreso extends Suelto {
    private static final double DIRECTO = 24;
    private static final double BUSCA_ESQUINA = 48;
    private static final double CERCA = 0.9;
    private static final int INTENTOS = 3;
    private static final int DURACION_MAXIMA = 600;
    private static final double PASO = 0.9;

    private Punto punto;
    private Vec3 lugar;
    private int intentos;
    private int ticks;
    private boolean llego;

    Regreso(NpcEntity npc) {
        super(npc);
    }

    @Override
    public Animo animo() {
        return Animo.TRANQUILO;
    }

    /** El punto del mapa al que llegó, o null si no pudo. */
    Punto llegoA() {
        return llego ? punto : null;
    }

    @Override
    public boolean tick() {
        if (++ticks > DURACION_MAXIMA) {
            return false;
        }
        if (punto == null && !escoger()) {
            return false;
        }
        abrirPuertas();
        double dx = npc.getX() - lugar.x;
        double dz = npc.getZ() - lugar.z;
        if (dx * dx + dz * dz < CERCA * CERCA && Math.abs(npc.getY() - lugar.y) < 1.5) {
            llego = true;
            return false;
        }
        if (vaEnCamino()) {
            return true;
        }
        if (++intentos > INTENTOS) {
            return false;
        }
        irA(lugar, PASO);
        return true;
    }

    private boolean escoger() {
        long hora = Poblacion.hora(npc.level());
        Punto destino = vecino.plan(hora, Poblacion.ritmo(npc.level())).tramo(hora).destino();
        punto = destino.distancia(new Punto("", npc.getX(), npc.getY(), npc.getZ())) < DIRECTO ? destino
                : vecino.poblacion().datos().caminos().cercano(vecino.ficha().mundo(), npc.getX(), npc.getY(), npc.getZ(), BUSCA_ESQUINA);
        if (punto != null) {
            lugar = new Vec3(punto.x(), Terreno.sueloCercano(npc.level(), punto.x(), punto.y(), punto.z()), punto.z());
        }
        return punto != null;
    }
}
