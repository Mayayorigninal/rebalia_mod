package rebalia.mod.entidad;

import net.minecraft.world.phys.Vec3;
import rebalia.mod.poblacion.Vecino;

/** Dónde se para quien llega a un lugar en el que ya hay alguien: a un lado, y no encima. */
final class Huecos {
    /** Entre dos que están parados. */
    private static final double SEPARADOS = 0.85;
    private static final double[] DISTANCIAS = {0.95, 1.4, 1.9, 2.5, 3.1};
    private static final int LADOS = 8;
    /** Hasta dónde puede quedarse si ya no cabe nadie más. */
    private static final double CERCA = 5;

    private Huecos() {
    }

    /** Si alguien más ya está parado ahí. */
    static boolean hayAlguien(NpcEntity npc, Vecino vecino, double x, double y, double z) {
        for (Vecino otro : vecino.poblacion().vecinos()) {
            NpcEntity cuerpo = otro.cuerpo();
            if (cuerpo == null || cuerpo == npc || cuerpo.level() != npc.level()) {
                continue;
            }
            Vec3 suyo = cuerpo.caminante().parado();
            if (suyo != null && Math.abs(suyo.y - y) < 1.5 && Math.hypot(suyo.x - x, suyo.z - z) < SEPARADOS) {
                return true;
            }
        }
        return false;
    }

    /** El lugar libre más cercano a ese, del lado por el que viene, o el mismo si no hay otro. */
    static Vec3 libre(NpcEntity npc, Vecino vecino, Vec3 sitio) {
        if (!hayAlguien(npc, vecino, sitio.x, sitio.y, sitio.z)) {
            return sitio;
        }
        double deDonde = Math.atan2(npc.getZ() - sitio.z, npc.getX() - sitio.x);
        for (double distancia : DISTANCIAS) {
            for (int i = 0; i < LADOS; i++) {
                // Primero de donde viene, y después uno y uno a cada lado.
                double angulo = deDonde + (i % 2 == 0 ? -1 : 1) * ((i + 1) / 2) * Math.TAU / LADOS;
                double x = sitio.x + Math.cos(angulo) * distancia;
                double z = sitio.z + Math.sin(angulo) * distancia;
                double y = Terreno.sueloCercano(npc.level(), x, sitio.y, z);
                if (Math.abs(y - sitio.y) < 0.6 && Terreno.esPlano(npc.level(), sitio.x, sitio.y, sitio.z, x, z)
                        && llega(npc, x, z) && !hayAlguien(npc, vecino, x, y, z)) {
                    return new Vec3(x, y, z);
                }
            }
        }
        // Está lleno: se queda donde alcanzó a llegar.
        Vec3 aqui = npc.position();
        return aqui.distanceToSqr(sitio) < CERCA * CERCA && !hayAlguien(npc, vecino, aqui.x, aqui.y, aqui.z) ? aqui : sitio;
    }

    /** Si puede dar los últimos pasos derecho, sin subirse a nada. */
    static boolean llega(NpcEntity npc, double x, double z) {
        return Terreno.esPlano(npc.level(), npc.getX(), npc.getY(), npc.getZ(), x, z);
    }
}
