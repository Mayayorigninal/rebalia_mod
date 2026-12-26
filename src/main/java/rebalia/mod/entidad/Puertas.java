package rebalia.mod.entidad;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import rebalia.mod.datos.Punto;
import rebalia.mod.datos.Ruta;

/** Abre las puertas de su camino y las cierra al pasar. Las de hierro no las abre nadie con la mano. */
final class Puertas {
    /** A cuántos bloques de una puerta se cierra: al caminar, para no hacerlo en la espalda, y al llegar a su lugar. */
    private static final double AL_CAMINAR = 1.6;
    private static final double AL_LLEGAR = 1;

    private final NpcEntity npc;
    /** Las que le falta cerrar, las haya abierto él o no. */
    private final List<BlockPos> pendientes = new ArrayList<>(2);

    Puertas(NpcEntity npc) {
        this.npc = npc;
    }

    /** Si en ese lugar hay una puerta, la abre y se acuerda de cerrarla. */
    void abrir(Level nivel, double x, double y, double z) {
        BlockPos pies = BlockPos.containing(x, y + 0.1, z);
        BlockState bloque = nivel.getBlockState(pies);
        if (!esPuerta(bloque)) {
            return;
        }
        if (!pendientes.contains(pies)) {
            pendientes.add(pies);
        }
        if (!bloque.getValue(BlockStateProperties.OPEN)) {
            mover(nivel, pies, bloque, true);
        }
    }

    /**
     * La misma ruta, pero cruzando cada puerta de frente. Quien marca un camino casi nunca pone un punto a cada
     * lado de la puerta, y en diagonal el cuerpo rozaría el marco.
     */
    static Ruta deFrente(Level nivel, Ruta ruta) {
        List<Punto> puntos = ruta.puntos();
        List<Punto> nuevos = new ArrayList<>();
        for (int i = 0; i < puntos.size(); i++) {
            Punto punto = puntos.get(i);
            Direction.Axis eje = punto.estrecho() ? ejeDelPaso(nivel, punto) : null;
            if (eje != null && i > 0) {
                ponerseDeFrente(punto, puntos.get(i - 1), eje, nuevos);
            }
            nuevos.add(punto);
            if (eje != null && i + 1 < puntos.size()) {
                ponerseDeFrente(punto, puntos.get(i + 1), eje, nuevos);
            }
        }
        return nuevos.size() == puntos.size() ? ruta : new Ruta(nuevos);
    }

    private static void ponerseDeFrente(Punto puerta, Punto otro, Direction.Axis eje, List<Punto> nuevos) {
        double hacia = eje == Direction.Axis.X ? otro.x() - puerta.x() : otro.z() - puerta.z();
        if (Math.abs(hacia) < 0.6) {
            return;
        }
        double paso = Math.clamp(hacia, -1, 1);
        nuevos.add(new Punto("", puerta.mundo(), puerta.x() + (eje == Direction.Axis.X ? paso : 0), puerta.y(),
                puerta.z() + (eje == Direction.Axis.Z ? paso : 0), Float.NaN, 0, true));
    }

    /** En qué dirección se cruza esa puerta o ese hueco. Null si no se sabe. */
    private static Direction.Axis ejeDelPaso(Level nivel, Punto punto) {
        BlockPos lugar = BlockPos.containing(punto.x(), punto.y() + 0.5, punto.z());
        if (!nivel.isLoaded(lugar)) {
            return null;
        }
        BlockState bloque = nivel.getBlockState(lugar);
        if (bloque.getBlock() instanceof DoorBlock || bloque.getBlock() instanceof FenceGateBlock) {
            return bloque.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis();
        }
        boolean cerradoEnX = !Terreno.cabe(nivel, punto.x() - 1, punto.y(), punto.z())
                && !Terreno.cabe(nivel, punto.x() + 1, punto.y(), punto.z());
        boolean cerradoEnZ = !Terreno.cabe(nivel, punto.x(), punto.y(), punto.z() - 1)
                && !Terreno.cabe(nivel, punto.x(), punto.y(), punto.z() + 1);
        return cerradoEnX == cerradoEnZ ? null : cerradoEnX ? Direction.Axis.Z : Direction.Axis.X;
    }

    static boolean esPuerta(BlockState bloque) {
        return bloque.getBlock() instanceof DoorBlock puerta && puerta.type().canOpenByHand()
                || bloque.getBlock() instanceof FenceGateBlock;
    }

    private void mover(Level nivel, BlockPos lugar, BlockState bloque, boolean abrir) {
        if (bloque.getBlock() instanceof DoorBlock puerta) {
            puerta.setOpen(npc, nivel, bloque, lugar, abrir);
        } else if (bloque.getBlock() instanceof FenceGateBlock reja) {
            nivel.setBlock(lugar, bloque.setValue(FenceGateBlock.OPEN, abrir), 10);
            nivel.playSound(null, lugar, abrir ? reja.openSound : reja.closeSound, SoundSource.BLOCKS, 1, 1);
        }
    }

    void cerrarAlCaminar(Level nivel) {
        cerrarDesde(nivel, AL_CAMINAR);
    }

    void cerrarAlLlegar(Level nivel) {
        cerrarDesde(nivel, AL_LLEGAR);
    }

    /** Al desaparecer no le queda ninguna por cerrar. */
    void cerrarTodas(Level nivel) {
        cerrarDesde(nivel, 0);
        pendientes.clear();
    }

    private void cerrarDesde(Level nivel, double distancia) {
        if (!pendientes.isEmpty()) {
            pendientes.removeIf(puerta -> !puerta.closerToCenterThan(npc.position(), distancia) && cerrar(nivel, puerta));
        }
    }

    /** Devuelve false si alguien más la está cruzando. */
    private boolean cerrar(Level nivel, BlockPos puerta) {
        if (!nivel.isLoaded(puerta)) {
            return true;
        }
        AABB paso = new AABB(puerta).inflate(0.9, 0.5, 0.9);
        if (!nivel.getEntities(npc, paso, otro -> otro instanceof LivingEntity).isEmpty()) {
            return false;
        }
        BlockState bloque = nivel.getBlockState(puerta);
        if (esPuerta(bloque) && bloque.getValue(BlockStateProperties.OPEN)) {
            mover(nivel, puerta, bloque, false);
        }
        return true;
    }
}
