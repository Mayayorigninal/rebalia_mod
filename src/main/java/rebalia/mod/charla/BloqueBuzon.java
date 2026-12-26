package rebalia.mod.charla;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import rebalia.mod.RebaliaMod;

/** Un buzón. Todos enseñan las cartas de quien lo toca, así que no guarda nada y da igual cuál se use. */
public final class BloqueBuzon extends HorizontalDirectionalBlock {
    private static final MapCodec<BloqueBuzon> CODEC = simpleCodec(BloqueBuzon::new);
    private static final VoxelShape POSTE = Block.box(6.5, 0, 6.5, 9.5, 8, 9.5);
    private static final VoxelShape DE_NORTE_A_SUR = Shapes.or(POSTE, Block.box(4, 8, 2, 12, 16, 14));
    private static final VoxelShape DE_ESTE_A_OESTE = Shapes.or(POSTE, Block.box(2, 8, 4, 14, 16, 12));

    public BloqueBuzon(Properties propiedades) {
        super(propiedades);
    }

    public BloqueBuzon() {
        this(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).sound(SoundType.METAL).strength(1.5f, 6).noOcclusion());
    }

    @Override
    protected MapCodec<BloqueBuzon> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> estados) {
        estados.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext contexto) {
        return defaultBlockState().setValue(FACING, contexto.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState estado, BlockGetter nivel, BlockPos lugar, CollisionContext contexto) {
        return estado.getValue(FACING).getAxis() == Direction.Axis.Z ? DE_NORTE_A_SUR : DE_ESTE_A_OESTE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState estado, Level nivel, BlockPos lugar, Player jugador, BlockHitResult golpe) {
        if (jugador instanceof ServerPlayer quien && RebaliaMod.poblacion() != null) {
            Cartero.abrir(quien);
        }
        return InteractionResult.sidedSuccess(nivel.isClientSide);
    }
}
