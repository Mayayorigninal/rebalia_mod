package rebalia.mod.poblacion;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import rebalia.mod.entidad.NpcEntity;
import rebalia.mod.entidad.Puertas;

/**
 * Cierra las puertas por las que pasan los NPCs, las haya abierto quien las haya abierto. Es uno solo para
 * todos: si cada quien cerrara la suya, quedaría abierta cuando desaparece a la mitad o alguien viene detrás.
 */
public final class Portero {
    private static final int REVISAR_CADA = 3;
    /** Ticks que una puerta sigue abierta después de que alguien la necesitó. */
    private static final int ESPERA = 10;
    /** A cuántos bloques de la puerta, por delante y por detrás, todavía se la cerraría en la cara o en la espalda. */
    private static final double PASO = 0.9;

    private final MinecraftServer servidor;
    /** Cada puerta en uso, con el tick en que se puede cerrar. */
    private final Map<GlobalPos, Integer> enUso = new HashMap<>();
    private int ticks;

    Portero(MinecraftServer servidor) {
        this.servidor = servidor;
    }

    /** Si en ese lugar hay una puerta, la abre para ese NPC. */
    public void abrir(NpcEntity npc, double x, double y, double z) {
        BlockPos lugar = BlockPos.containing(x, y + 0.1, z);
        BlockState bloque = npc.level().getBlockState(lugar);
        if (Puertas.esPuerta(bloque)) {
            enUso.put(GlobalPos.of(npc.level().dimension(), lugar), ticks + ESPERA);
            Puertas.mover(npc, npc.level(), lugar, bloque, true);
        }
    }

    void tick() {
        if (++ticks % REVISAR_CADA == 0 && !enUso.isEmpty()) {
            enUso.entrySet().removeIf(puerta -> puerta.getValue() <= ticks && cerrar(puerta.getKey(), false));
        }
    }

    void cerrarTodas() {
        enUso.keySet().removeIf(puerta -> cerrar(puerta, true));
    }

    /** Devuelve false si hay que intentarlo después: alguien la está cruzando o no está cargada. */
    private boolean cerrar(GlobalPos puerta, boolean aunqueEstorbe) {
        ServerLevel nivel = servidor.getLevel(puerta.dimension());
        if (nivel == null || !nivel.isLoaded(puerta.pos())) {
            return nivel == null;
        }
        BlockState bloque = nivel.getBlockState(puerta.pos());
        if (Puertas.esPuerta(bloque) && bloque.getValue(BlockStateProperties.OPEN)) {
            if (!aunqueEstorbe && laCruzaAlguien(nivel, puerta.pos(), bloque)) {
                return false;
            }
            Puertas.mover(null, nivel, puerta.pos(), bloque, false);
        }
        return true;
    }

    /** Un NPC que ya está en su lugar no cuenta: con una cama junto a la puerta, se quedaría abierta toda la noche. */
    private static boolean laCruzaAlguien(ServerLevel nivel, BlockPos puerta, BlockState bloque) {
        boolean enX = bloque.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis() == Direction.Axis.X;
        AABB paso = new AABB(puerta).inflate(enX ? PASO : 0, 0.5, enX ? 0 : PASO);
        return !nivel.getEntities((Entity) null, paso, alguien -> alguien instanceof NpcEntity npc
                ? npc.caminante().vaCaminando()
                : alguien instanceof Mob || alguien instanceof Player && !alguien.isSpectator()).isEmpty();
    }
}
