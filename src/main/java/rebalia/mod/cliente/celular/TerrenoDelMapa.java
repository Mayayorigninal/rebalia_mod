package rebalia.mod.cliente.celular;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

/**
 * Pintado propio de terreno con relieve y sombras direccionales (NO), profundidad de agua,
 * contornos sutiles en desniveles fuertes y tinte suave de bioma en pasto.
 */
final class TerrenoDelMapa {
    static final int SIN_CHUNK = 0xFF282420;
    private static final int SIN_ALTURA = Integer.MIN_VALUE;

    private TerrenoDelMapa() {
    }

    static void pintar(ClientLevel mundo, NativeImage imagen, int lado, int origenX, int origenZ) {
        int mitad = lado / 2;
        int grid = lado + 2;
        int[] alturas = new int[grid * grid];
        int[] coloresBase = new int[lado * lado];
        int[] profAgua = new int[lado * lado];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int minY = mundo.getMinBuildHeight();

        // Primera pasada: alturas (con borde de 1 bloque para sombreado exacto en orillas) y color base.
        for (int gz = 0; gz < grid; gz++) {
            int wz = origenZ - mitad + gz - 1;
            for (int gx = 0; gx < grid; gx++) {
                int wx = origenX - mitad + gx - 1;
                LevelChunk chunk = mundo.getChunkSource().getChunkNow(wx >> 4, wz >> 4);
                int gi = gz * grid + gx;
                if (chunk == null) {
                    alturas[gi] = SIN_ALTURA;
                    continue;
                }
                int hy = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, wx & 15, wz & 15);
                MapColor color = MapColor.NONE;
                BlockState tope = Blocks.AIR.defaultBlockState();
                int yHallado = SIN_ALTURA;
                for (int cy = hy; cy >= minY && cy >= hy - 6; cy--) {
                    pos.set(wx, cy, wz);
                    BlockState bloque = chunk.getBlockState(pos);
                    MapColor c = bloque.getMapColor(mundo, pos);
                    if (c != MapColor.NONE) {
                        color = c;
                        tope = bloque;
                        yHallado = cy;
                        break;
                    }
                }
                alturas[gi] = yHallado;

                if (gx >= 1 && gx <= lado && gz >= 1 && gz <= lado) {
                    int idx = (gz - 1) * lado + (gx - 1);
                    if (color == MapColor.NONE || yHallado == SIN_ALTURA) {
                        coloresBase[idx] = SIN_CHUNK;
                        continue;
                    }
                    int abgr = color.calculateRGBColor(MapColor.Brightness.NORMAL);
                    if (tope.getFluidState().is(FluidTags.WATER)) {
                        int prof = 0;
                        for (int wy = yHallado; wy >= minY && wy > yHallado - 12; wy--) {
                            pos.set(wx, wy, wz);
                            if (chunk.getBlockState(pos).getFluidState().is(FluidTags.WATER)) {
                                prof++;
                            } else {
                                break;
                            }
                        }
                        profAgua[idx] = prof;
                    } else if (tope.is(Blocks.GRASS_BLOCK)) {
                        pos.set(wx, yHallado, wz);
                        int biomaRgb = mundo.getBiome(pos).value().getGrassColor(wx, wz);
                        abgr = mezclarBioma(abgr, biomaRgb, 0.32f);
                    }
                    coloresBase[idx] = abgr;
                }
            }
        }

        // Segunda pasada: sombreado direccional NO, contornos en riscos y profundidad de agua.
        for (int pz = 0; pz < lado; pz++) {
            for (int px = 0; px < lado; px++) {
                int idx = pz * lado + px;
                int base = coloresBase[idx];
                if (base == SIN_CHUNK) {
                    imagen.setPixelRGBA(px, pz, SIN_CHUNK);
                    continue;
                }
                int gi = (pz + 1) * grid + (px + 1);
                int h = alturas[gi];
                int hOeste = alturas[gi - 1];
                int hNorte = alturas[gi - grid];
                int dhx = hOeste == SIN_ALTURA ? 0 : h - hOeste;
                int dhz = hNorte == SIN_ALTURA ? 0 : h - hNorte;
                int prof = profAgua[idx];

                float luz;
                if (prof > 0) {
                    // Agua más oscura cuanto más honda, con leve brillo en orillas.
                    luz = Mth.clamp(1.06f - prof * 0.036f, 0.62f, 1.04f);
                } else {
                    float pendiente = Mth.clamp((dhx * 0.55f + dhz * 0.85f) * 0.065f, -0.24f, 0.22f);
                    luz = 1.0f + pendiente;
                    int salto = Math.max(Math.abs(dhx), Math.abs(dhz));
                    if (salto >= 3) {
                        luz -= 0.12f;
                    }
                    // Ligero contraste por altura respecto al nivel del mar (63).
                    luz += Mth.clamp((h - 63) * 0.0018f, -0.06f, 0.09f);
                    luz = Mth.clamp(luz, 0.68f, 1.22f);
                }
                // MapColor.calculateRGBColor devuelve ABGR (r en bits bajos).
                int r = Mth.clamp(Math.round((base & 0xFF) * luz), 0, 255);
                int g = Mth.clamp(Math.round(((base >> 8) & 0xFF) * luz), 0, 255);
                int b = Mth.clamp(Math.round(((base >> 16) & 0xFF) * luz), 0, 255);
                imagen.setPixelRGBA(px, pz, 0xFF000000 | (b << 16) | (g << 8) | r);
            }
        }
    }

    /** Mezcla un color ABGR de mapa con un color RGB de bioma (pasto) de forma sutil. */
    private static int mezclarBioma(int abgrMapa, int rgbBioma, float peso) {
        int mr = abgrMapa & 0xFF;
        int mg = (abgrMapa >> 8) & 0xFF;
        int mb = (abgrMapa >> 16) & 0xFF;
        int br = (rgbBioma >> 16) & 0xFF;
        int bg = (rgbBioma >> 8) & 0xFF;
        int bb = rgbBioma & 0xFF;
        int r = Math.round(mr * (1f - peso) + br * peso);
        int g = Math.round(mg * (1f - peso) + bg * peso);
        int b = Math.round(mb * (1f - peso) + bb * peso);
        return 0xFF000000 | (b << 16) | (g << 8) | r;
    }
}
