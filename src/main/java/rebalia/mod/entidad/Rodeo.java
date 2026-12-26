package rebalia.mod.entidad;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import rebalia.mod.datos.Posicion;
import rebalia.mod.datos.Ruta;

/** Rodea lo que tapa el camino, con el buscador de rutas y la física de Minecraft. */
final class Rodeo {
    private static final int DURACION_MAXIMA = 400;
    private static final double ESCALON = 1.5;

    private final NpcEntity npc;
    private final Posicion meta = new Posicion();
    private double avanceAlVolver;
    private int ticks;
    private boolean activo;

    Rodeo(NpcEntity npc) {
        this.npc = npc;
    }

    boolean activo() {
        return activo;
    }

    void cancelar() {
        if (activo) {
            activo = false;
            npc.getNavigation().stop();
            npc.setDeltaMovement(Vec3.ZERO);
            npc.setSpeed(0);
        }
    }

    /** El primer lugar de la ruta, después de ese avance, donde cabe de pie. */
    double siguienteHueco(Ruta ruta, double desde) {
        for (double prueba = desde; prueba < ruta.largo(); prueba += 0.5) {
            ruta.en(prueba, 0, meta);
            double suelo = Terreno.sueloCercano(npc.level(), meta.x, meta.y, meta.z);
            // Encima de un muro también se cabe, pero nadie llega ahí caminando.
            boolean alcanza = Math.min(Math.abs(suelo - meta.y), Math.abs(suelo - npc.getY())) < ESCALON;
            if (alcanza && Terreno.cabe(npc.level(), meta.x, suelo, meta.z)) {
                return prueba;
            }
        }
        return ruta.largo();
    }

    /** Es lo caro: busca cómo llegar caminando a la ruta, del otro lado del obstáculo. */
    void empezar(Ruta ruta, double desde) {
        avanceAlVolver = siguienteHueco(ruta, desde);
        ruta.en(avanceAlVolver, 0, meta);
        meta.y = Terreno.sueloCercano(npc.level(), meta.x, meta.y, meta.z);
        // La física de Minecraft da un brinco si los pies empiezan hundidos, aunque sea en la orilla de un camino.
        npc.setPos(npc.getX(), Terreno.apoyo(npc.level(), npc.getX(), npc.getY(), npc.getZ(), npc.getBbWidth() / 2), npc.getZ());
        var camino = npc.getNavigation().createPath(BlockPos.containing(meta.x, meta.y + 0.1, meta.z), 0);
        npc.setDeltaMovement(Vec3.ZERO);
        activo = camino != null && camino.canReach() && npc.getNavigation().moveTo(camino, 1);
        ticks = 0;
    }

    /** Devuelve el avance de la ruta en el que vuelve a la vía, o NaN mientras no llegue. */
    double seguir() {
        double dx = npc.getX() - meta.x;
        double dz = npc.getZ() - meta.z;
        boolean llego = dx * dx + dz * dz < 0.5;
        if (llego || npc.getNavigation().isDone() || ++ticks > DURACION_MAXIMA) {
            cancelar();
        }
        return llego ? avanceAlVolver : Double.NaN;
    }
}
