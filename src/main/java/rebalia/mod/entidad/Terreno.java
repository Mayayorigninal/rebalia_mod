package rebalia.mod.entidad;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Preguntas rápidas sobre el suelo, para caminar sin la física de Minecraft. */
public final class Terreno {
    /** Lo que sube y baja sin buscar otro camino: un bloque hacia arriba, tres hacia abajo. */
    static final double SUBE = 1.01;
    static final double BAJA = 3.2;
    private static final double ALTO = 1.75;
    /** Cuánto puede cambiar el suelo de un punto marcado antes de que deje de ser el mismo lugar. */
    private static final double DESFASE = 1.5;
    /** Un poco más que medio cuerpo: ahí ya está pisando el bloque con el que topa. */
    static final double DELANTE = 0.4;

    private Terreno() {
    }

    /** Si hay algo encima que tapa la lluvia. */
    public static boolean hayTecho(Level nivel, double x, double y, double z) {
        return nivel.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z)) > y + 1.5;
    }

    /**
     * La altura del suelo en esa columna, la primera que se encuentra bajando desde «desde» hasta «hasta».
     * Devuelve NaN si no hay suelo entre las dos alturas.
     */
    public static double suelo(Level nivel, double x, double z, double desde, double hasta) {
        BlockPos.MutableBlockPos lugar = new BlockPos.MutableBlockPos();
        int bloqueX = Mth.floor(x);
        int bloqueZ = Mth.floor(z);
        for (int y = Mth.floor(desde); y >= Mth.floor(hasta) - 1; y--) {
            BlockState bloque = nivel.getBlockState(lugar.set(bloqueX, y, bloqueZ));
            // Nadie camina por el canto de una puerta.
            if (bloque.isAir() || bloque.getBlock() instanceof DoorBlock || bloque.getBlock() instanceof FenceGateBlock) {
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

    /** Si una persona pasa por ahí, aunque sea de lado y pisando la orilla de una losa. */
    public static boolean cabe(Level nivel, double x, double y, double z) {
        return cabe(nivel, x, y, z, false);
    }

    /** «Holgado» es sin rozar nada a los lados, ni una silla. Lo que mide una alfombra no cuenta. */
    private static boolean cabe(Level nivel, double x, double y, double z, boolean holgado) {
        double medioAncho = holgado ? 0.3 : 0.2;
        return nivel.noBlockCollision(null, new AABB(x - medioAncho, y + (holgado ? 0.2 : 0.6), z - medioAncho,
                x + medioAncho, y + ALTO, z + medioAncho));
    }

    /** Si lo que estorba es una puerta. No cuenta como estorbo, porque se abre. */
    private static boolean hayPuerta(Level nivel, double x, double suelo, double z) {
        for (int esquina = 0; esquina < 4; esquina++) {
            BlockPos lugar = BlockPos.containing(x + (esquina % 2 == 0 ? 0.2 : -0.2), suelo + 0.1, z + (esquina < 2 ? 0.2 : -0.2));
            if (Puertas.esPuerta(nivel.getBlockState(lugar))) {
                return true;
            }
        }
        return false;
    }

    /** Lo más alto que pisa un cuerpo de ese ancho, si no pasa de un escalón. */
    static double apoyo(Level nivel, double x, double y, double z, double medioAncho) {
        double mayor = y;
        for (int esquina = 0; esquina < 4; esquina++) {
            double suelo = suelo(nivel, x + (esquina % 2 == 0 ? medioAncho : -medioAncho),
                    z + (esquina < 2 ? medioAncho : -medioAncho), y + 0.6, y);
            if (suelo > mayor) {
                mayor = suelo;
            }
        }
        return mayor;
    }

    /** El suelo más cercano a esa altura, o la misma altura si no hay ninguno cerca. */
    static double sueloCercano(Level nivel, double x, double y, double z) {
        double mejor = y;
        double menor = Double.MAX_VALUE;
        double suelo = suelo(nivel, x, z, y + 3, y - 4);
        while (!Double.isNaN(suelo)) {
            // Donde no cabe de pie, como debajo de una mesa, solo cuenta si no hay otro.
            boolean sirve = cabe(nivel, x, suelo, z) || hayPuerta(nivel, x, suelo, z);
            double distancia = Math.abs(suelo - y) + (sirve ? 0 : 10);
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

    /**
     * A qué altura queda quien llega caminando a ese lugar, o NaN si no cabe.
     *
     * @param y      la altura de donde viene
     * @param suelo  la altura del suelo en ese lugar
     * @param haciaX hacia dónde camina, junto con «haciaZ»: el escalón que está por subir no es un estorbo
     */
    static double alPasar(Level nivel, double x, double y, double z, double suelo, double haciaX, double haciaZ, boolean holgado) {
        // Al bajar un escalón, el cuerpo todavía asoma sobre el de arriba.
        if (cabe(nivel, x, Math.max(suelo, y), z, holgado)) {
            return suelo;
        }
        double x2 = x + haciaX * DELANTE;
        double z2 = z + haciaZ * DELANTE;
        double arriba = suelo(nivel, x2, z2, y + SUBE, y);
        return arriba > suelo && cabe(nivel, x2, arriba, z2, holgado) ? arriba : Double.NaN;
    }

    /** Si entre dos lugares el suelo casi no sube ni baja: ni una mesa, ni la orilla de un compostador. */
    static boolean esPlano(Level nivel, double x1, double y, double z1, double x2, double z2) {
        int pasos = Math.max(1, (int) Math.ceil(Math.hypot(x2 - x1, z2 - z1) * 5));
        for (int i = 0; i <= pasos; i++) {
            double x = x1 + (x2 - x1) * i / pasos;
            double z = z1 + (z2 - z1) * i / pasos;
            double suelo = suelo(nivel, x, z, y + SUBE, y - SUBE);
            if (!(Math.abs(suelo - y) < 0.6) || !cabe(nivel, x, suelo, z)) {
                return false;
            }
        }
        return true;
    }

    /** Si se puede caminar derecho entre dos lugares, de ida y de vuelta: dejarse caer no cuenta. */
    public static boolean seCamina(Level nivel, double x1, double y1, double z1, double x2, double y2, double z2) {
        double largo = Math.hypot(x2 - x1, z2 - z1);
        double haciaX = largo == 0 ? 0 : (x2 - x1) / largo;
        double haciaZ = largo == 0 ? 0 : (z2 - z1) / largo;
        double y = sueloCercano(nivel, x1, y1, z1);
        if (Math.abs(y - y1) >= DESFASE) {
            return false;
        }
        int pasos = Math.max(1, (int) Math.ceil(largo * 4));
        for (int i = 0; i <= pasos; i++) {
            double x = x1 + (x2 - x1) * i / pasos;
            double z = z1 + (z2 - z1) * i / pasos;
            double suelo = suelo(nivel, x, z, y + SUBE, y - SUBE);
            if (Double.isNaN(suelo)) {
                return false;
            }
            y = hayPuerta(nivel, x, suelo, z) ? suelo : alPasar(nivel, x, y, z, suelo, haciaX, haciaZ, false);
            if (Double.isNaN(y)) {
                return false;
            }
        }
        return Math.abs(y - y2) < DESFASE;
    }
}
