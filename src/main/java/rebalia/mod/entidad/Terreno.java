package rebalia.mod.entidad;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Preguntas rápidas sobre el suelo, para caminar sin la física de Minecraft. */
public final class Terreno {
    /** Lo que sube y baja sin buscar otro camino: un bloque hacia arriba, tres hacia abajo. */
    static final double SUBE = 1.01;
    static final double BAJA = 3.2;
    /** La mitad de lo ancho que es alguien, y lo mínimo por lo que pasa si no hay otro lado. */
    static final double HOLGADO = 0.3;
    static final double JUSTO = 0.2;
    private static final double ALTO = 1.75;

    private Terreno() {
    }

    /**
     * La altura del suelo en esa columna, la primera que se encuentra bajando desde «desde» hasta «hasta».
     * Devuelve NaN si no hay suelo entre las dos alturas.
     */
    static double suelo(Level nivel, double x, double z, double desde, double hasta) {
        BlockPos.MutableBlockPos lugar = new BlockPos.MutableBlockPos();
        int bloqueX = Mth.floor(x);
        int bloqueZ = Mth.floor(z);
        for (int y = Mth.floor(desde); y >= Mth.floor(hasta) - 1; y--) {
            BlockState bloque = nivel.getBlockState(lugar.set(bloqueX, y, bloqueZ));
            if (bloque.isAir()) {
                continue;
            }
            VoxelShape forma = bloque.getCollisionShape(nivel, lugar);
            if (forma.isEmpty()) {
                continue;
            }
            // Los escalones tienen dos alturas en el mismo bloque: importa la del punto exacto.
            double tope = forma == Shapes.block() ? 1 : forma.max(Direction.Axis.Y, z - bloqueZ, x - bloqueX);
            double altura = y + tope;
            if (altura <= desde && altura >= hasta) {
                return altura;
            }
        }
        return Double.NaN;
    }

    /** Si una persona cabe de pie ahí. */
    static boolean cabe(Level nivel, double x, double y, double z) {
        return cabe(nivel, x, y, z, JUSTO);
    }

    static boolean cabe(Level nivel, double x, double y, double z, double medioAncho) {
        return nivel.noBlockCollision(null, new AABB(x - medioAncho, y + 0.05, z - medioAncho,
                x + medioAncho, y + ALTO, z + medioAncho));
    }

    /** El suelo más cercano a esa altura, o la misma altura si no hay ninguno cerca. */
    static double sueloCercano(Level nivel, double x, double y, double z) {
        double mejor = y;
        double menor = Double.MAX_VALUE;
        double suelo = suelo(nivel, x, z, y + 3, y - 4);
        while (!Double.isNaN(suelo)) {
            // Donde no cabe de pie, como debajo de una mesa, solo cuenta si no hay otro.
            double distancia = Math.abs(suelo - y) + (cabe(nivel, x, suelo, z) ? 0 : 10);
            if (distancia < menor) {
                menor = distancia;
                mejor = suelo;
            }
            suelo = suelo(nivel, x, z, suelo - 0.4, y - 4);
        }
        return mejor;
    }

    /** El suelo bajo alguien que está parado, salta o vuela bajito, o NaN si está muy alto. */
    public static double sueloDebajo(Level nivel, double x, double y, double z) {
        return suelo(nivel, x, z, y + 0.3, y - 4);
    }

    /** Si se puede caminar derecho entre dos lugares. Una puerta cerrada no estorba, porque se abre. */
    public static boolean seCamina(Level nivel, double x1, double y1, double z1, double x2, double y2, double z2) {
        int pasos = Math.max(1, (int) Math.ceil(Math.hypot(x2 - x1, z2 - z1) * 4));
        double y = sueloCercano(nivel, x1, y1, z1);
        for (int i = 0; i <= pasos; i++) {
            double x = x1 + (x2 - x1) * i / pasos;
            double z = z1 + (z2 - z1) * i / pasos;
            double suelo = suelo(nivel, x, z, y + SUBE, y - BAJA);
            if (Double.isNaN(suelo) || !cabe(nivel, x, Math.max(suelo, y), z)
                    && !Puertas.esPuerta(nivel.getBlockState(BlockPos.containing(x, suelo + 0.1, z)))) {
                return false;
            }
            y = suelo;
        }
        return Math.abs(y - y2) < 1.5;
    }
}
