package rebalia.mod.caminos;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import rebalia.mod.entidad.Terreno;

/** {@link Suelo} en un mundo de Minecraft. Nunca carga chunks. */
record SueloDelJuego(Level nivel) implements Suelo {
    private static final double ESCALON = 1.05;
    private static final int TECHO_MAS_ALTO = 8;

    @Override
    public double altura(double x, double z, double cerca) {
        if (!nivel.isLoaded(BlockPos.containing(x, cerca, z))) {
            return Double.NaN;
        }
        double suelo = Terreno.suelo(nivel, x, z, cerca + ESCALON, cerca - ESCALON);
        return !Double.isNaN(suelo) && Terreno.cabe(nivel, x, suelo, z) ? suelo : Double.NaN;
    }

    @Override
    public String bloque(double x, double y, double z) {
        BlockState bloque = nivel.getBlockState(BlockPos.containing(x, y - 0.05, z));
        return BuiltInRegistries.BLOCK.getKey(bloque.getBlock()).toString();
    }

    @Override
    public boolean cubierto(double x, double y, double z) {
        BlockPos.MutableBlockPos lugar = BlockPos.containing(x, y + 0.1, z).mutable();
        for (int i = 0; i < TECHO_MAS_ALTO; i++) {
            lugar.move(0, 1, 0);
            BlockState bloque = nivel.getBlockState(lugar);
            // Una barrera no se ve, así que nadie diría que es un techo.
            if (!bloque.is(BlockTags.LEAVES) && !bloque.is(Blocks.BARRIER) && !bloque.getCollisionShape(nivel, lugar).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean seCamina(Trazo.Huella a, Trazo.Huella b) {
        return Terreno.seCamina(nivel, a.x(), a.y(), a.z(), b.x(), b.y(), b.z());
    }
}
