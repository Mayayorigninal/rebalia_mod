package rebalia.mod.muestra;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Un terreno de 11×11 bloques. Se construye como si la calle quedara al norte, con «x» a lo largo de la calle
 * y «z» hacia el fondo; al final cada bloque se gira hacia la calle que le toca. La altura 0 es sobre el suelo.
 */
final class Lote {
    static final int LADO = 11;
    private static final int SIN_REACCIONES = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private final ServerLevel nivel;
    private final BlockPos centro;
    private final Rotation giro;
    private final List<BlockPos> puestos = new ArrayList<>();

    Lote(ServerLevel nivel, BlockPos centro, Rotation giro) {
        this.nivel = nivel;
        this.centro = centro;
        this.giro = giro;
    }

    BlockPos en(int x, int y, int z) {
        return centro.offset(new BlockPos(x - LADO / 2, y, z - LADO / 2).rotate(giro));
    }

    /** Los grados hacia los que mira alguien que, sin girar el lote, miraría hacia esa dirección. */
    int mira(Direction direccion) {
        return (int) giro.rotate(direccion).toYRot();
    }

    void poner(int x, int y, int z, BlockState bloque) {
        BlockPos lugar = en(x, y, z);
        nivel.setBlock(lugar, bloque.rotate(nivel, lugar, giro), SIN_REACCIONES);
        puestos.add(lugar);
    }

    void poner(int x, int y, int z, Block bloque) {
        poner(x, y, z, bloque.defaultBlockState());
    }

    void llenar(int x1, int y1, int z1, int x2, int y2, int z2, Block bloque) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) {
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                    poner(x, y, z, bloque);
                }
            }
        }
    }

    /** @param respaldo el lado alto del escalón */
    void escalon(int x, int y, int z, Block bloque, Direction respaldo) {
        poner(x, y, z, bloque.defaultBlockState().setValue(StairBlock.FACING, respaldo));
    }

    void puerta(int x, int z, Block bloque) {
        BlockState puerta = bloque.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
        poner(x, 0, z, puerta);
        poner(x, 1, z, puerta.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    /** La almohada queda en ese bloque y los pies hacia la calle. */
    void cama(int x, int z, Block bloque) {
        BlockState cama = bloque.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH);
        poner(x, 0, z - 1, cama.setValue(BedBlock.PART, BedPart.FOOT));
        poner(x, 0, z, cama.setValue(BedBlock.PART, BedPart.HEAD));
    }

    void farolColgado(int x, int y, int z) {
        poner(x, y, z, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
    }

    /** Une cercas, vidrios y escalones con sus vecinos. Se llama cuando todo está puesto. */
    void unir() {
        for (BlockPos lugar : puestos) {
            BlockState antes = nivel.getBlockState(lugar);
            BlockState despues = Block.updateFromNeighbourShapes(antes, nivel, lugar);
            if (despues != antes && !despues.isAir()) {
                nivel.setBlock(lugar, despues, SIN_REACCIONES);
            }
        }
    }
}
