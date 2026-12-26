package rebalia.mod.entidad;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

/** El ruido de los pasos. Lo hace cada cliente con los NPCs que tiene cerca, sin que el servidor mande nada. */
final class Pasos {
    private static final double ALCANCE = 12;
    /** Lo que avanza la animación de caminar entre un pie y el otro. */
    private static final float ZANCADA = Mth.PI / 0.6662f;
    private static final float VOLUMEN = 0.1f;

    private int anterior;

    void tick(NpcEntity npc) {
        int paso = (int) (npc.walkAnimation.position() / ZANCADA);
        if (paso == anterior) {
            return;
        }
        anterior = paso;
        BlockPos piso = npc.getOnPos();
        BlockState bloque = npc.level().getBlockState(piso);
        if (npc.walkAnimation.speed() > 0.2f && !bloque.isAir() && npc.level().hasNearbyAlivePlayer(
                npc.getX(), npc.getY(), npc.getZ(), ALCANCE)) {
            SoundType sonido = bloque.getSoundType(npc.level(), piso, npc);
            npc.level().playLocalSound(npc.getX(), npc.getY(), npc.getZ(), sonido.getStepSound(), SoundSource.NEUTRAL,
                    sonido.getVolume() * VOLUMEN, sonido.getPitch(), false);
        }
    }
}
