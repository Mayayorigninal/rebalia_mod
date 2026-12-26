package rebalia.mod.entidad;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import rebalia.mod.RebaliaMod;
import rebalia.mod.poblacion.Vecino;

/** Busca la cama o el asiento junto al punto al que llegó un NPC, y cuida que nadie más se acueste ahí. */
public final class Acomodo {
    private static final int ALCANCE = 2;

    private Acomodo() {
    }

    /** La almohada de la cama libre más cercana, o null. */
    static BlockPos cama(Level nivel, Vec3 cerca, Predicate<BlockPos> libre) {
        return masCercano(nivel, cerca, (lugar, bloque) -> bloque.getBlock() instanceof BedBlock
                && bloque.getValue(BedBlock.PART) == BedPart.HEAD && !bloque.getValue(BedBlock.OCCUPIED) && libre.test(lugar));
    }

    /** Un jugador no se acuesta encima de quien ya duerme ahí, ni hace suya esa cama. */
    public static void alTocarUnBloque(PlayerInteractEvent.RightClickBlock evento) {
        BlockState bloque = evento.getLevel().getBlockState(evento.getPos());
        if (!(bloque.getBlock() instanceof BedBlock) || RebaliaMod.poblacion() == null || evento.getLevel().isClientSide) {
            return;
        }
        BlockPos almohada = bloque.getValue(BedBlock.PART) == BedPart.HEAD ? evento.getPos()
                : evento.getPos().relative(bloque.getValue(BedBlock.FACING));
        Vecino duerme = RebaliaMod.poblacion().ocupante(evento.getLevel(), almohada);
        if (duerme != null) {
            evento.getEntity().displayClientMessage(Component.literal("Ahí duerme " + duerme.ficha().nombre() + "."), true);
            evento.setCanceled(true);
            evento.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** El escalón libre más cercano para sentarse, o null. */
    static BlockPos asiento(Level nivel, Vec3 cerca, Predicate<BlockPos> libre) {
        return masCercano(nivel, cerca, (lugar, bloque) -> bloque.getBlock() instanceof StairBlock
                && bloque.getValue(StairBlock.HALF) == Half.BOTTOM && libre.test(lugar)
                && nivel.getBlockState(lugar.above()).getCollisionShape(nivel, lugar.above()).isEmpty());
    }

    /** Hacia dónde queda viendo quien se sienta: de espaldas a la parte alta del escalón. */
    static float giroDelAsiento(BlockState escalon) {
        return escalon.getValue(StairBlock.FACING).getOpposite().toYRot();
    }

    /** La dirección en la que apunta la cabeza de quien se acuesta. */
    static float giroDeLaCama(BlockState cama) {
        Direction direccion = cama.getValue(BedBlock.FACING);
        return direccion.getOpposite().toYRot();
    }

    private interface Condicion {
        boolean sirve(BlockPos lugar, BlockState bloque);
    }

    private static BlockPos masCercano(Level nivel, Vec3 cerca, Condicion condicion) {
        BlockPos centro = BlockPos.containing(cerca.x, cerca.y + 0.1, cerca.z);
        BlockPos mejor = null;
        double menor = Double.MAX_VALUE;
        for (BlockPos lugar : BlockPos.betweenClosed(centro.offset(-ALCANCE, -1, -ALCANCE),
                centro.offset(ALCANCE, 1, ALCANCE))) {
            double distancia = lugar.distToCenterSqr(cerca);
            if (distancia < menor && condicion.sirve(lugar, nivel.getBlockState(lugar))) {
                menor = distancia;
                mejor = lugar.immutable();
            }
        }
        return mejor;
    }
}
