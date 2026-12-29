package rebalia.mod.mapeo;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import rebalia.mod.casas.Mueble;
import rebalia.mod.entidad.Puertas;
import rebalia.mod.entidad.Terreno;

/** {@link Vista} en un mundo de Minecraft. Nunca carga chunks. */
public record VistaDelJuego(Level nivel) implements Vista {
    private static final double ESCALON = 1.05;

    @Override
    public double suelo(int x, int z, double cerca) {
        if (!nivel.isLoaded(BlockPos.containing(x, cerca, z))) {
            return Double.NaN;
        }
        double suelo = Terreno.suelo(nivel, x + 0.5, z + 0.5, cerca + ESCALON, cerca - ESCALON);
        return Double.isNaN(suelo) || Puertas.esPuerta(nivel.getBlockState(BlockPos.containing(x, suelo + 0.1, z)))
                || Terreno.cabe(nivel, x + 0.5, suelo, z + 0.5) ? suelo : Double.NaN;
    }

    @Override
    public boolean techo(Celda celda) {
        return Terreno.hayTecho(nivel, celda.x() + 0.5, celda.y(), celda.z() + 0.5);
    }

    @Override
    public Mueble mueble(Bloque bloque) {
        return Reconocedor.queEs(nivel, new BlockPos(bloque.x(), bloque.y(), bloque.z()));
    }

    @Override
    public Bloque principal(Bloque bloque) {
        BlockPos lugar = new BlockPos(bloque.x(), bloque.y(), bloque.z());
        BlockState cual = nivel.getBlockState(lugar);
        if (cual.getBlock() instanceof BedBlock && cual.getValue(BedBlock.PART) == BedPart.FOOT) {
            lugar = lugar.relative(cual.getValue(BedBlock.FACING));
        }
        return new Bloque(lugar.getX(), lugar.getY(), lugar.getZ());
    }

    @Override
    public boolean seCamina(Celda a, Celda b) {
        return Terreno.seCamina(nivel, a.x() + 0.5, a.y(), a.z() + 0.5, b.x() + 0.5, b.y(), b.z() + 0.5);
    }
}
