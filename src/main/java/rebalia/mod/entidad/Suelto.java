package rebalia.mod.entidad;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import rebalia.mod.poblacion.Vecino;

/**
 * Lo que un NPC hace lejos de sus caminos marcados: pelear, huir o regresar. Mientras dura se mueve con la física y el
 * buscador de rutas de Minecraft. Es lo caro, así que las rutas hacen fila en {@link rebalia.mod.poblacion.ColaDeRutas}.
 */
public abstract class Suelto {
    private static final int DIRECCIONES = 16;

    protected final NpcEntity npc;
    protected final Vecino vecino;
    private Vec3 meta;
    private double paso;
    private boolean enFila;
    private boolean llega = true;

    protected Suelto(NpcEntity npc) {
        this.npc = npc;
        this.vecino = npc.vecino();
    }

    /** Una vez por tick, después de la física. Devuelve false cuando ya terminó. */
    public abstract boolean tick();

    public abstract Animo animo();

    /** Al dejarlo, haya terminado o no. */
    public void terminar() {
        parar();
    }

    /** Pide ir a ese lugar. La ruta se busca cuando le toque su turno. */
    protected final void irA(Vec3 lugar, double rapidez) {
        meta = lugar;
        paso = rapidez;
        if (!enFila) {
            enFila = true;
            vecino.poblacion().rutas().pedir(this::buscar);
        }
    }

    private boolean buscar() {
        enFila = false;
        if (meta == null || npc.isRemoved() || !npc.isAlive() || npc.caminante().aparte() != this) {
            return false;
        }
        if (!npc.onGround() && !npc.isInWater()) {
            // En el aire Minecraft no busca camino, y al bajar de los rieles pasa un tick así.
            enFila = true;
            vecino.poblacion().rutas().pedir(this::buscar);
            return true;
        }
        Path ruta = npc.getNavigation().createPath(BlockPos.containing(meta.x, meta.y + 0.1, meta.z), 0);
        llega = ruta != null && ruta.canReach();
        npc.getNavigation().moveTo(ruta, paso);
        meta = null;
        return true;
    }

    /** Si la última ruta que se buscó sí llega. */
    protected final boolean llega() {
        return llega;
    }

    /** Un lugar donde pararse, a esos bloques como mucho y lo más lejos posible de ahí. Null si está acorralado. */
    protected final Vec3 lejosDe(Vec3 peligro, double alcance) {
        Vec3 mejor = null;
        double mayor = Math.sqrt(npc.distanceToSqr(peligro)) + 1;
        for (int i = 0; i < DIRECCIONES; i++) {
            double angulo = (i + npc.getRandom().nextDouble()) * Math.PI * 2 / DIRECCIONES;
            double largo = alcance * (0.6 + npc.getRandom().nextDouble() * 0.4);
            double x = npc.getX() + Math.cos(angulo) * largo;
            double z = npc.getZ() + Math.sin(angulo) * largo;
            if (!npc.level().isLoaded(BlockPos.containing(x, npc.getY(), z))) {
                continue;
            }
            double y = Terreno.suelo(npc.level(), x, z, npc.getY() + 2.5, npc.getY() - 3);
            // Un poco al azar, para que no huyan todos en fila.
            double lejos = Double.isNaN(y) ? 0 : Math.sqrt(peligro.distanceToSqr(x, y, z)) + npc.getRandom().nextDouble() * 2;
            if (lejos > mayor && Terreno.cabe(npc.level(), x, y, z) && npc.level().getFluidState(BlockPos.containing(x, y + 0.1, z)).isEmpty()) {
                mayor = lejos;
                mejor = new Vec3(x, y, z);
            }
        }
        return mejor;
    }

    protected final boolean vaEnCamino() {
        return meta != null || !npc.getNavigation().isDone();
    }

    protected final void parar() {
        meta = null;
        npc.getNavigation().stop();
        npc.setSpeed(0);
        npc.setZza(0);
        npc.setXxa(0);
    }

    /** Abre las puertas por las que pasa. Las cierra el portero. */
    protected final void abrirPuertas() {
        Path ruta = npc.getNavigation().getPath();
        if (ruta != null && !ruta.isDone()) {
            Vec3 siguiente = ruta.getNextEntityPos(npc);
            vecino.poblacion().portero().abrir(npc, npc.getX(), npc.getY(), npc.getZ());
            vecino.poblacion().portero().abrir(npc, siguiente.x, siguiente.y, siguiente.z);
        }
    }

    protected final void mirar(Entity otro) {
        npc.getLookControl().setLookAt(otro, 60, 60);
        if (!vaEnCamino()) {
            npc.voltear(otro.position(), 30);
        }
    }
}
