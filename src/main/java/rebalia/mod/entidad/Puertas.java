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

/** Abre la puerta que estorba y cierra la que dejó atrás. Las de hierro no las abre nadie con la mano. */
final class Puertas {
    private static final double LEJOS = 1.6;

    private final NpcEntity npc;
    private BlockPos abierta;

    Puertas(NpcEntity npc) {
        this.npc = npc;
    }

    /** Abre la puerta de ese lugar, si hay una cerrada. */
    void abrir(Level nivel, double x, double y, double z) {
        BlockPos pies = BlockPos.containing(x, y + 0.1, z);
        BlockState bloque = nivel.getBlockState(pies);
        if (esPuerta(bloque) && !bloque.getValue(BlockStateProperties.OPEN)) {
            cerrar(nivel);
            mover(nivel, pies, bloque, true);
            abierta = pies;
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

    /** Se llama al avanzar: cierra la puerta cuando ya pasó y nadie más está en ella. */
    void cerrarSiYaPaso(Level nivel) {
        if (abierta != null && !abierta.closerToCenterThan(npc.position(), LEJOS)
                && nivel.getEntitiesOfClass(LivingEntity.class, new AABB(abierta).inflate(0.9, 0.5, 0.9)).isEmpty()) {
            cerrar(nivel);
        }
    }

    /** Al desaparecer no deja puertas abiertas. */
    void cerrar(Level nivel) {
        if (abierta != null && nivel.isLoaded(abierta)) {
            BlockState bloque = nivel.getBlockState(abierta);
            if (esPuerta(bloque) && bloque.getValue(BlockStateProperties.OPEN)) {
                mover(nivel, abierta, bloque, false);
            }
        }
        abierta = null;
    }
}
