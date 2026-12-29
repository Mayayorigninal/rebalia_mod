package rebalia.mod.muestra;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LeavesBlock;
import rebalia.mod.Registros;

/** Dibuja los edificios del pueblo de muestra, cada uno dentro de su lote. */
final class Edificios {
    /** Los materiales de una casa. */
    private record Madera(Block tabla, Block tronco, Block techo, Block remate, Block puerta, Block mueble) {
    }

    private static final Madera[] MADERAS = {
        new Madera(Blocks.OAK_PLANKS, Blocks.STRIPPED_OAK_LOG, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB,
                Blocks.SPRUCE_DOOR, Blocks.OAK_STAIRS),
        new Madera(Blocks.WHITE_TERRACOTTA, Blocks.DARK_OAK_LOG, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB,
                Blocks.DARK_OAK_DOOR, Blocks.SPRUCE_STAIRS),
        new Madera(Blocks.BIRCH_PLANKS, Blocks.SPRUCE_LOG, Blocks.BRICK_STAIRS, Blocks.BRICK_SLAB,
                Blocks.OAK_DOOR, Blocks.BIRCH_STAIRS),
        new Madera(Blocks.SPRUCE_PLANKS, Blocks.STRIPPED_SPRUCE_LOG, Blocks.DEEPSLATE_TILE_STAIRS,
                Blocks.DEEPSLATE_TILE_SLAB, Blocks.BIRCH_DOOR, Blocks.SPRUCE_STAIRS),
        new Madera(Blocks.STONE_BRICKS, Blocks.OAK_LOG, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB,
                Blocks.OAK_DOOR, Blocks.DARK_OAK_STAIRS)
    };
    private static final Block[] CAMAS = {Blocks.RED_BED, Blocks.BLUE_BED, Blocks.GREEN_BED, Blocks.YELLOW_BED,
        Blocks.WHITE_BED, Blocks.CYAN_BED};
    private static final Block[] FLORES = {Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY,
        Blocks.AZURE_BLUET, Blocks.ALLIUM};

    private final RandomSource azar;

    Edificios(RandomSource azar) {
        this.azar = azar;
    }

    private <T> T uno(T[] opciones) {
        return opciones[azar.nextInt(opciones.length)];
    }

    /** Casa con cuatro camas al fondo y dos mesas. La puerta queda en (5, 2). */
    void casa(Lote lote) {
        Madera m = uno(MADERAS);
        cascaron(lote, m);
        for (int x = 2; x <= 8; x += 2) {
            lote.cama(x, 8, uno(CAMAS));
        }
        mesa(lote, 3, 4, m.mueble);
        mesa(lote, 7, 4, m.mueble);
        lote.poner(2, 0, 3, Blocks.BARREL);
        lote.poner(8, 0, 3, Blocks.CRAFTING_TABLE);
        lote.poner(3, 0, 8, Blocks.CHEST);
        lote.poner(7, 0, 8, Blocks.BOOKSHELF);
        jardin(lote);
    }

    /** Una mesa con un asiento a cada lado. */
    private static void mesa(Lote lote, int x, int z, Block silla) {
        lote.poner(x, 0, z, Blocks.SPRUCE_FENCE);
        lote.poner(x, 1, z, Blocks.BROWN_CARPET);
        lote.escalon(x - 1, 0, z, silla, Direction.WEST);
        lote.escalon(x + 1, 0, z, silla, Direction.EAST);
    }

    private void cascaron(Lote lote, Madera m) {
        lote.llenar(1, -1, 2, 9, -1, 9, m.tabla == Blocks.STONE_BRICKS ? Blocks.OAK_PLANKS : Blocks.SPRUCE_PLANKS);
        for (int y = 0; y <= 2; y++) {
            lote.llenar(1, y, 2, 9, y, 2, m.tabla);
            lote.llenar(1, y, 9, 9, y, 9, m.tabla);
            lote.llenar(1, y, 2, 1, y, 9, m.tabla);
            lote.llenar(9, y, 2, 9, y, 9, m.tabla);
        }
        for (int x : new int[] {1, 9}) {
            lote.llenar(x, 0, 2, x, 2, 2, m.tronco);
            lote.llenar(x, 0, 9, x, 2, 9, m.tronco);
            lote.poner(x, 1, 4, Blocks.GLASS_PANE);
            lote.poner(x, 1, 6, Blocks.GLASS_PANE);
        }
        for (int x : new int[] {3, 7}) {
            lote.poner(x, 1, 2, Blocks.GLASS_PANE);
            lote.poner(x, 1, 9, Blocks.GLASS_PANE);
        }
        techo(lote, m, 0, 10);
        lote.puerta(5, 2, m.puerta);
        lote.farolColgado(5, 5, 6);
        lote.llenar(5, -1, 0, 5, -1, 1, Blocks.DIRT_PATH);
    }

    /** Techo de dos aguas, con las puntas de las paredes rellenas. */
    private static void techo(Lote lote, Madera m, int x1, int x2) {
        for (int i = 0; i <= 4; i++) {
            for (int x = x1; x <= x2; x++) {
                lote.escalon(x, 2 + i, 1 + i, m.techo, Direction.SOUTH);
                lote.escalon(x, 2 + i, 10 - i, m.techo, Direction.NORTH);
            }
            if (i > 0 && i < 4) {
                lote.llenar(x1 + 1, 2 + i, 2 + i, x1 + 1, 2 + i, 9 - i, m.tabla);
                lote.llenar(x2 - 1, 2 + i, 2 + i, x2 - 1, 2 + i, 9 - i, m.tabla);
            }
        }
        lote.llenar(x1, 7, 5, x2, 7, 6, m.remate);
    }

    private void jardin(Lote lote) {
        for (int x = 1; x <= 9; x++) {
            if (x != 5 && azar.nextInt(3) > 0) {
                lote.poner(x, 0, 1, uno(FLORES));
            }
        }
        if (azar.nextBoolean()) {
            lote.poner(0, 0, 0, Blocks.OAK_FENCE);
            lote.poner(0, 1, 0, Blocks.LANTERN);
        }
    }

    /** Taberna o comedor: la misma casa, llena de mesas. */
    void taberna(Lote lote) {
        Madera m = MADERAS[4];
        cascaron(lote, m);
        for (int x : new int[] {3, 7}) {
            mesa(lote, x, 4, m.mueble);
            mesa(lote, x, 6, m.mueble);
        }
        lote.llenar(2, 0, 8, 8, 0, 8, Blocks.BARREL);
        lote.llenar(2, 1, 8, 8, 1, 8, Blocks.BARREL);
        jardin(lote);
    }

    void biblioteca(Lote lote) {
        cascaron(lote, MADERAS[3]);
        lote.llenar(2, 0, 8, 8, 2, 8, Blocks.BOOKSHELF);
        lote.llenar(2, 0, 4, 2, 1, 7, Blocks.BOOKSHELF);
        lote.llenar(8, 0, 4, 8, 1, 7, Blocks.BOOKSHELF);
        lote.poner(4, 0, 7, Blocks.LECTERN);
        lote.poner(6, 0, 7, Blocks.LECTERN);
    }

    void templo(Lote lote) {
        cascaron(lote, MADERAS[1]);
        for (int x : new int[] {3, 4, 6, 7}) {
            lote.escalon(x, 0, 4, Blocks.OAK_STAIRS, Direction.NORTH);
            lote.escalon(x, 0, 6, Blocks.OAK_STAIRS, Direction.NORTH);
        }
        lote.llenar(4, 0, 8, 6, 0, 8, Blocks.POLISHED_ANDESITE);
        lote.poner(4, 1, 8, Blocks.CANDLE);
        lote.poner(6, 1, 8, Blocks.CANDLE);
        lote.llenar(5, 7, 5, 5, 9, 6, Blocks.WHITE_TERRACOTTA);
        lote.poner(5, 10, 5, Blocks.OAK_FENCE);
    }

    void cuartel(Lote lote) {
        cascaron(lote, MADERAS[4]);
        lote.poner(2, 0, 3, Blocks.SMITHING_TABLE);
        lote.poner(8, 0, 3, Blocks.GRINDSTONE);
        lote.llenar(2, 0, 8, 4, 1, 8, Blocks.CHISELED_BOOKSHELF);
        lote.poner(6, 0, 8, Blocks.TARGET);
        lote.poner(8, 0, 8, Blocks.TARGET);
    }

    /** Techo sobre postes, para que se vea a la gente trabajar. */
    void taller(Lote lote, Block suelo, Block techo, Block... herramientas) {
        lote.llenar(1, -1, 2, 9, -1, 8, suelo);
        for (int x : new int[] {1, 9}) {
            lote.llenar(x, 0, 2, x, 2, 2, Blocks.OAK_FENCE);
            lote.llenar(x, 0, 8, x, 2, 8, Blocks.SPRUCE_LOG);
        }
        lote.llenar(2, 0, 8, 8, 1, 8, Blocks.STONE_BRICKS);
        lote.llenar(0, 3, 1, 10, 3, 9, techo);
        lote.llenar(1, 4, 3, 9, 4, 7, techo);
        lote.farolColgado(3, 2, 5);
        lote.farolColgado(7, 2, 5);
        for (int i = 0; i < herramientas.length; i++) {
            lote.poner(2 + i * 6 / Math.max(1, herramientas.length - 1), 0, 7, herramientas[i]);
        }
        lote.llenar(5, -1, 0, 5, -1, 1, Blocks.DIRT_PATH);
    }

    /** Dos puestos con mostrador. Los vendedores se paran detrás, viendo a la calle. */
    void mercado(Lote lote, Block tela, Block otraTela) {
        lote.llenar(0, -1, 0, 10, -1, 10, Blocks.STONE_BRICKS);
        for (int x : new int[] {1, 4, 6, 9}) {
            lote.llenar(x, 0, 2, x, 2, 2, Blocks.OAK_FENCE);
            lote.llenar(x, 0, 5, x, 2, 5, Blocks.OAK_FENCE);
        }
        for (int x = 0; x <= 10; x++) {
            if (x != 5) {
                lote.llenar(x, 3, 1, x, 3, 6, x % 2 == 0 ? tela : otraTela);
            }
        }
        for (int x : new int[] {2, 7}) {
            lote.poner(x, 0, 2, Blocks.BARREL);
            lote.poner(x + 1, 0, 2, Blocks.COMPOSTER);
            lote.poner(x, 0, 5, Blocks.MELON);
            lote.poner(x + 1, 0, 5, Blocks.HAY_BLOCK);
        }
        banca(lote, 2, 9);
        banca(lote, 7, 9);
        // A los lados del pasillo: en medio, la gente se subía en ellos para pasar.
        lote.poner(4, 0, 7, Registros.BUZON.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.EAST));
        lote.poner(6, 0, 7, Registros.CAJERO.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.WEST));
    }

    private static void banca(Lote lote, int x, int z) {
        lote.escalon(x, 0, z, Blocks.SPRUCE_STAIRS, Direction.SOUTH);
        lote.escalon(x + 1, 0, z, Blocks.SPRUCE_STAIRS, Direction.SOUTH);
    }

    void parque(Lote lote) {
        arbol(lote, 2, 2);
        arbol(lote, 8, 8);
        lote.llenar(5, -1, 0, 5, -1, 10, Blocks.DIRT_PATH);
        lote.llenar(0, -1, 5, 10, -1, 5, Blocks.DIRT_PATH);
        banca(lote, 7, 4);
        banca(lote, 2, 7);
        for (int i = 0; i < 14; i++) {
            int x = azar.nextInt(11);
            int z = azar.nextInt(11);
            if (x != 5 && z != 5 && z != 4 && z != 7 && x != 2 && x != 8) {
                lote.poner(x, 0, z, uno(FLORES));
            }
        }
    }

    void arbol(Lote lote, int x, int z) {
        var hojas = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int y = 3; y <= 6; y++) {
                    int distancia = Math.abs(dx) + Math.abs(dz) + (y > 4 ? (y - 4) * 2 : 0);
                    if (distancia <= 3) {
                        lote.poner(x + dx, y, z + dz, hojas);
                    }
                }
            }
        }
        lote.llenar(x, 0, z, x, 4, z, Blocks.OAK_LOG);
    }

    void granja(Lote lote) {
        Block cultivo = uno(new Block[] {Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES});
        for (int x = 1; x <= 9; x++) {
            for (int z = 1; z <= 9; z++) {
                if (x == 5) {
                    lote.poner(x, -1, z, Blocks.DIRT_PATH);
                } else if (x == 3 || x == 7) {
                    lote.poner(x, -1, z, Blocks.WATER);
                } else {
                    lote.poner(x, -1, z, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
                    lote.poner(x, 0, z, ((CropBlock) cultivo).getStateForAge(3 + azar.nextInt(5)));
                }
            }
        }
        for (int i = 0; i <= 10; i++) {
            if (i != 5) {
                lote.poner(i, 0, 0, Blocks.OAK_FENCE);
            }
            lote.poner(i, 0, 10, Blocks.OAK_FENCE);
            lote.poner(0, 0, i, Blocks.OAK_FENCE);
            lote.poner(10, 0, i, Blocks.OAK_FENCE);
        }
        lote.poner(5, -1, 0, Blocks.DIRT_PATH);
        lote.poner(5, 0, 9, Blocks.HAY_BLOCK);
        lote.poner(5, 1, 9, Blocks.CARVED_PUMPKIN);
    }

    void estanque(Lote lote) {
        lote.llenar(2, -1, 3, 8, -1, 8, Blocks.WATER);
        lote.llenar(3, -1, 2, 7, -1, 9, Blocks.WATER);
        lote.poner(3, 0, 5, Blocks.LILY_PAD);
        lote.poner(6, 0, 7, Blocks.LILY_PAD);
        for (int x : new int[] {1, 9}) {
            lote.poner(x, 0, 8, Blocks.SUGAR_CANE);
            lote.poner(x, 1, 8, Blocks.SUGAR_CANE);
        }
    }

    void corral(Lote lote) {
        for (int i = 0; i <= 10; i++) {
            lote.poner(i, 0, 10, Blocks.SPRUCE_FENCE);
            lote.poner(0, 0, i, Blocks.SPRUCE_FENCE);
            lote.poner(10, 0, i, Blocks.SPRUCE_FENCE);
            lote.poner(i, 0, 0, i == 5 ? Blocks.SPRUCE_FENCE_GATE : Blocks.SPRUCE_FENCE);
        }
        lote.poner(2, 0, 8, Blocks.HAY_BLOCK);
        lote.poner(3, 0, 8, Blocks.HAY_BLOCK);
        lote.poner(2, 1, 8, Blocks.HAY_BLOCK);
        lote.poner(8, 0, 8, Blocks.WATER_CAULDRON.defaultBlockState()
                .setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 3));
    }

    void fuente(Lote lote) {
        lote.llenar(0, -1, 0, 10, -1, 10, Blocks.STONE_BRICKS);
        lote.llenar(3, 0, 3, 7, 0, 7, Blocks.STONE_BRICK_WALL);
        lote.llenar(4, 0, 4, 6, 0, 6, Blocks.WATER);
        lote.llenar(5, 0, 5, 5, 2, 5, Blocks.CHISELED_STONE_BRICKS);
        lote.poner(5, 3, 5, Blocks.SEA_LANTERN);
        for (int x : new int[] {1, 9}) {
            for (int z : new int[] {1, 9}) {
                lote.poner(x, 0, z, Blocks.OAK_FENCE);
                lote.poner(x, 1, z, Blocks.OAK_FENCE);
                lote.poner(x, 2, z, Blocks.LANTERN);
            }
        }
    }
}
