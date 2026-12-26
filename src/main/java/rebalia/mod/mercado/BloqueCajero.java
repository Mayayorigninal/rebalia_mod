package rebalia.mod.mercado;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import rebalia.mod.RebaliaMod;

/** El banco. No guarda nada: el dinero está en la cuenta de cada jugador. Solo se pone y se quita en creativo. */
public final class BloqueCajero extends HorizontalDirectionalBlock {
    private static final MapCodec<BloqueCajero> CODEC = simpleCodec(BloqueCajero::new);

    public BloqueCajero(Properties propiedades) {
        super(propiedades);
    }

    public BloqueCajero() {
        this(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL).strength(-1, 3_600_000).noLootTable()
                .pushReaction(PushReaction.BLOCK).isValidSpawn((estado, nivel, lugar, tipo) -> false));
    }

    @Override
    protected MapCodec<BloqueCajero> codec() {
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
    protected InteractionResult useWithoutItem(BlockState estado, Level nivel, BlockPos lugar, Player jugador, BlockHitResult golpe) {
        if (jugador instanceof ServerPlayer quien && RebaliaMod.mercado() != null) {
            RebaliaMod.mercado().abrirCajero(quien, lugar);
        }
        return InteractionResult.sidedSuccess(nivel.isClientSide);
    }
}
