package rebalia.mod.entidad;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import rebalia.mod.datos.Punto;
import rebalia.mod.datos.Ruta;

/** Preguntas sobre puertas y rejas. Quién las cierra lo decide {@link rebalia.mod.poblacion.Portero}. */
public final class Puertas {
    private Puertas() {
    }

    /**
     * La misma ruta, pero cruzando cada puerta de frente. Quien marca un camino casi nunca pone un punto a cada
     * lado de la puerta, y en diagonal el cuerpo rozaría el marco.
     */
    static Ruta deFrente(Level nivel, Ruta ruta) {
        List<Punto> puntos = ruta.puntos();
        List<Punto> nuevos = new ArrayList<>();
        List<Double> anchos = new ArrayList<>();
        for (int i = 0; i < puntos.size(); i++) {
            Punto punto = puntos.get(i);
            Direction.Axis eje = punto.estrecho() ? ejeDelPaso(nivel, punto) : null;
            if (eje != null && i > 0) {
                ponerseDeFrente(punto, puntos.get(i - 1), eje, nuevos);
            }
            nuevos.add(punto);
            while (anchos.size() < nuevos.size() - 1) {
                anchos.add(ruta.anchos().get(i - 1));
            }
            if (eje != null && i + 1 < puntos.size()) {
                ponerseDeFrente(punto, puntos.get(i + 1), eje, nuevos);
                while (anchos.size() < nuevos.size() - 1) {
                    anchos.add(ruta.anchos().get(i));
                }
            }
        }
        return nuevos.size() == puntos.size() ? ruta : new Ruta(nuevos, anchos);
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

    /** Si se abre con la mano. Las de hierro no. */
    public static boolean esPuerta(BlockState bloque) {
        return bloque.getBlock() instanceof DoorBlock puerta && puerta.type().canOpenByHand()
                || bloque.getBlock() instanceof FenceGateBlock;
    }

    /** La abre o la cierra, si no estaba así. «quien» puede ser null. */
    public static void mover(Entity quien, Level nivel, BlockPos lugar, BlockState bloque, boolean abrir) {
        if (bloque.getValue(BlockStateProperties.OPEN) == abrir) {
            return;
        }
        if (bloque.getBlock() instanceof DoorBlock puerta) {
            puerta.setOpen(quien, nivel, bloque, lugar, abrir);
        } else if (bloque.getBlock() instanceof FenceGateBlock reja) {
            nivel.setBlock(lugar, bloque.setValue(FenceGateBlock.OPEN, abrir), 10);
            nivel.playSound(null, lugar, abrir ? reja.openSound : reja.closeSound, SoundSource.BLOCKS, 1, 1);
        }
    }
}
