package rebalia.mod.mapeo;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.neoforged.neoforge.common.Tags;
import rebalia.mod.RebaliaMod;
import rebalia.mod.casas.Mueble;
import rebalia.mod.entidad.Puertas;
import rebalia.mod.entidad.Terreno;

/** Para qué le sirve a un vecino cada bloque de Minecraft. Los de otros mods se enseñan en bloques/, y lo enseñado gana. */
public final class Reconocedor {
    private static final Map<Block, Mueble> PUESTOS = Map.ofEntries(
            Map.entry(Blocks.ANVIL, Mueble.puesto("herrero")), Map.entry(Blocks.CHIPPED_ANVIL, Mueble.puesto("herrero")),
            Map.entry(Blocks.DAMAGED_ANVIL, Mueble.puesto("herrero")), Map.entry(Blocks.SMITHING_TABLE, Mueble.puesto("herrero")),
            Map.entry(Blocks.BLAST_FURNACE, Mueble.puesto("herrero")), Map.entry(Blocks.GRINDSTONE, Mueble.puesto("herrero")),
            Map.entry(Blocks.CRAFTING_TABLE, Mueble.puesto("clavar")), Map.entry(Blocks.STONECUTTER, Mueble.puesto("clavar")),
            Map.entry(Blocks.FURNACE, Mueble.puesto("panadero")), Map.entry(Blocks.SMOKER, Mueble.puesto("mezclar")),
            Map.entry(Blocks.CAULDRON, Mueble.puesto("mezclar")), Map.entry(Blocks.WATER_CAULDRON, Mueble.puesto("mezclar")),
            Map.entry(Blocks.COMPOSTER, Mueble.puesto("granjero")), Map.entry(Blocks.LECTERN, Mueble.puesto("bibliotecario")),
            Map.entry(Blocks.CARTOGRAPHY_TABLE, Mueble.puesto("cartografo")), Map.entry(Blocks.FLETCHING_TABLE, Mueble.puesto("flechero")));

    private Reconocedor() {
    }

    /** Null si no le sirve a nadie. */
    public static Mueble queEs(Level nivel, BlockPos lugar) {
        BlockState bloque = nivel.getBlockState(lugar);
        if (bloque.isAir()) {
            return null;
        }
        Mueble ensenado = ensenado(bloque);
        if (ensenado != null) {
            return ensenado;
        }
        Block cual = bloque.getBlock();
        if (cual instanceof BedBlock) {
            return Mueble.CAMA;
        } else if (Puertas.esPuerta(bloque)) {
            return cual instanceof DoorBlock ? Mueble.PUERTA : Mueble.PORTON;
        } else if (cual instanceof StairBlock) {
            return esAsiento(nivel, lugar, bloque) ? Mueble.ASIENTO : null;
        } else if (cual instanceof FarmBlock) {
            return Mueble.puesto("granjero");
        } else if (cual instanceof ChestBlock || cual instanceof BarrelBlock || bloque.is(Tags.Blocks.CHESTS) || bloque.is(Tags.Blocks.BARRELS)) {
            return Mueble.GUARDAR;
        } else if (cual instanceof BellBlock) {
            return Mueble.CAMPANA;
        } else if (cual instanceof SignBlock) {
            return Mueble.LETRERO;
        }
        return PUESTOS.get(cual);
    }

    public static String id(BlockState bloque) {
        return BuiltInRegistries.BLOCK.getKey(bloque.getBlock()).toString();
    }

    /** Si alguien escribió en bloques/ que ese bloque sirve para eso. */
    public static boolean leEnsenaron(BlockState bloque, Mueble que) {
        return que.equals(ensenado(bloque));
    }

    private static Mueble ensenado(BlockState bloque) {
        Map<String, Mueble> ensenados = RebaliaMod.poblacion() == null ? Map.of() : RebaliaMod.poblacion().datos().bloques();
        return ensenados.isEmpty() ? null : ensenados.get(id(bloque));
    }

    /** Un escalón con lugar para sentarse por el que no se sube a ningún lado. */
    private static boolean esAsiento(Level nivel, BlockPos lugar, BlockState bloque) {
        if (bloque.getValue(StairBlock.HALF) != Half.BOTTOM || !nivel.getBlockState(lugar.above()).getCollisionShape(nivel, lugar.above()).isEmpty()) {
            return false;
        }
        BlockPos atras = lugar.relative(bloque.getValue(StairBlock.FACING));
        double suelo = Terreno.suelo(nivel, atras.getX() + 0.5, atras.getZ() + 0.5, lugar.getY() + 1.6, lugar.getY() + 0.95);
        // Detrás del respaldo puede haber un mueble, pero nadie sube por su silla a una mesa.
        return Double.isNaN(suelo) || !Terreno.cabe(nivel, atras.getX() + 0.5, suelo, atras.getZ() + 0.5)
                || PUESTOS.containsKey(nivel.getBlockState(atras).getBlock()) || nivel.getBlockState(atras).getBlock() instanceof BarrelBlock;
    }
}
