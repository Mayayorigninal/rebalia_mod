package rebalia.pruebas;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rebalia.mod.RebaliaMod;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Hora;
import rebalia.mod.entidad.NpcEntity;
import rebalia.mod.poblacion.Vecino;

/** Caminar por la ruta marcada: puertas, desniveles, muros y jugadores que estorban. */
@GameTestHolder(RebaliaMod.ID)
@PrefixGameTestTemplate(false)
public final class PruebasDeCaminar {
    private static final String PATIO = "patio";

    private PruebasDeCaminar() {
    }

    /** Una persona que sale de la casita por esos puntos. */
    private static Escenario conQuienSale(GameTestHelper prueba, String adentro, String afuera) {
        var escenario = new Escenario(prueba, "6:58");
        escenario.casa();
        escenario.escribir("caminos/patio.yml", """
                puntos:
                  adentro: %s
                  puerta: {en: @5.5,8.5, estrecho: sí}
                  afuera: %s
                caminos:
                  - [adentro, puerta, afuera]
                """.formatted(adentro, afuera));
        escenario.escribir("npcs/nora.yml", """
                nombre: Nora
                agenda:
                  variacion: 0
                  horas:
                    - {hora: 7:00, hacer: esperar, en: afuera}
                    - {hora: 6:00, hacer: esperar, en: adentro}
                """);
        escenario.cargar();
        escenario.jugador(14.5, 14.5);
        return escenario;
    }

    /** Falla si mientras camina se mete en una pared o en una puerta cerrada. */
    private static void revisarQueNoAtraviese(Escenario escenario) {
        NpcEntity nora = escenario.cuerpo("nora");
        if (nora != null && nora.caminante().vaCaminando()) {
            var cuerpo = nora.getBoundingBox().deflate(0.1, 0, 0.1).move(0, 0.05, 0);
            escenario.prueba.assertTrue(escenario.nivel.noBlockCollision(nora, cuerpo),
                    "Nora atravesó algo en " + nora.position().subtract(escenario.en(0, 0)));
        }
    }

    @GameTest(template = PATIO, batch = "obstaculo", timeoutTicks = 800)
    public static void rodeaLoQueTapaElCamino(GameTestHelper prueba) {
        var escenario = Escenario.conCaminante(prueba);
        for (int z = 9; z <= 14; z++) {
            escenario.poner(11, 0, z, Blocks.STONE.defaultBlockState());
            escenario.poner(11, 1, z, Blocks.STONE.defaultBlockState());
        }
        escenario.jugador(11.5, 18.5);
        prueba.onEachTick(() -> {
            NpcEntity nora = escenario.cuerpo("nora");
            if (nora != null) {
                prueba.assertTrue(escenario.nivel.noBlockCollision(nora, nora.getBoundingBox().deflate(0.1)),
                        "Nora se metió en la pared en " + nora.position().subtract(escenario.en(0, 0)));
            }
        });
        prueba.succeedWhen(() -> prueba.assertTrue(escenario.estaEn("nora", 20.5, 11.5), "Nora no llegó"));
    }

    /** Una cerca o un vidrio no llenan su bloque, pero tampoco se atraviesan. */
    @GameTest(template = PATIO, batch = "cerca", timeoutTicks = 1200)
    public static void rodeaUnaCercaYUnVidrio(GameTestHelper prueba) {
        var escenario = Escenario.conCaminante(prueba);
        for (int z = 9; z <= 14; z++) {
            escenario.poner(8, 0, z, deNorteASur(Blocks.OAK_FENCE));
            escenario.poner(14, 0, z, deNorteASur(Blocks.GLASS_PANE));
            escenario.poner(14, 1, z, deNorteASur(Blocks.GLASS_PANE));
        }
        escenario.jugador(11.5, 18.5);
        prueba.onEachTick(() -> revisarQueNoAtraviese(escenario));
        prueba.succeedWhen(() -> prueba.assertTrue(escenario.estaEn("nora", 20.5, 11.5), "Nora no llegó"));
    }

    private static BlockState deNorteASur(Block bloque) {
        return bloque.defaultBlockState().setValue(CrossCollisionBlock.NORTH, true).setValue(CrossCollisionBlock.SOUTH, true);
    }

    @GameTest(template = PATIO, batch = "estorbo", timeoutTicks = 400)
    public static void leDaLaVueltaAlJugadorParado(GameTestHelper prueba) {
        var escenario = Escenario.conCaminante(prueba);
        JugadorFalso jugador = escenario.jugador(11.5, 11.5);
        double[] cerca = {100};
        prueba.onEachTick(() -> {
            NpcEntity nora = escenario.cuerpo("nora");
            if (nora != null) {
                cerca[0] = Math.min(cerca[0], nora.distanceTo(jugador));
            }
        });
        prueba.succeedWhen(() -> {
            prueba.assertTrue(escenario.estaEn("nora", 20.5, 11.5), "Nora no llegó");
            prueba.assertTrue(cerca[0] > 0.7, "Nora atravesó al jugador: pasó a " + cerca[0]);
        });
    }

    @GameTest(template = PATIO, batch = "mudanza", timeoutTicks = 500)
    public static void rodeaUnEstorboYAunAsiAbreLaPuerta(GameTestHelper prueba) {
        var escenario = conQuienSale(prueba, "@5.5,3.5", "@5.5,14.5");
        // Alguien dejó dos muebles entre su lugar y la puerta.
        for (int x = 4; x <= 5; x++) {
            escenario.poner(x, 0, 6, Blocks.BOOKSHELF.defaultBlockState());
            escenario.poner(x, 1, 6, Blocks.BOOKSHELF.defaultBlockState());
        }
        prueba.succeedWhen(() -> {
            prueba.assertTrue(escenario.estaEn("nora", 5.5, 14.5), "Nora no llegó");
            prueba.assertTrue(!escenario.puertaAbierta(5, 8), "Dejó la puerta abierta");
        });
    }

    @GameTest(template = PATIO, batch = "diagonal", timeoutTicks = 200)
    public static void cruzaDeFrenteUnaPuertaMarcadaEnDiagonal(GameTestHelper prueba) {
        var escenario = conQuienSale(prueba, "@7.5,7.5", "@10.5,9.6");
        prueba.onEachTick(() -> revisarQueNoAtraviese(escenario));
        prueba.succeedWhen(() -> prueba.assertTrue(escenario.estaEn("nora", 10.5, 9.6), "Nora no llegó"));
    }

    @GameTest(template = PATIO, batch = "zaguan", timeoutTicks = 250)
    public static void cruzaDosPuertasSeguidasYCierraLasDos(GameTestHelper prueba) {
        var escenario = conQuienSale(prueba, "@5.5,3.5", "@5.5,14.5");
        escenario.puerta(5, 9);
        escenario.puerta(5, 11);
        prueba.onEachTick(() -> revisarQueNoAtraviese(escenario));
        prueba.succeedWhen(() -> {
            prueba.assertTrue(escenario.estaEn("nora", 5.5, 14.5), "Nora no llegó");
            for (int z : new int[] {8, 9, 11}) {
                prueba.assertTrue(!escenario.puertaAbierta(5, z), "Dejó abierta la puerta de z=" + z);
            }
        });
    }

    @GameTest(template = PATIO, batch = "portazo", timeoutTicks = 250)
    public static void noSeSubeALaPuertaSiSeLaCierran(GameTestHelper prueba) {
        var escenario = conQuienSale(prueba, "@5.5,3.5", "@5.5,14.5");
        prueba.onEachTick(() -> {
            NpcEntity nora = escenario.cuerpo("nora");
            BlockPos puerta = escenario.bloque(5, 0, 8);
            if (nora != null && escenario.puertaAbierta(5, 8) && nora.distanceToSqr(puerta.getCenter()) < 0.8) {
                ((DoorBlock) Blocks.OAK_DOOR).setOpen(null, escenario.nivel, escenario.nivel.getBlockState(puerta), puerta, false);
            }
            escenario.revisarAltura(0.05);
        });
        prueba.succeedWhen(() -> prueba.assertTrue(escenario.estaEn("nora", 5.5, 14.5), "Nora no llegó"));
    }

    /** Quien desaparece a media puerta no la deja abierta, aunque haya un animal parado al lado. */
    @GameTest(template = PATIO, batch = "portero", timeoutTicks = 250)
    public static void seCierraAunqueDesaparezcaQuienCruzaba(GameTestHelper prueba) {
        var escenario = conQuienSale(prueba, "@5.5,3.5", "@5.5,14.5");
        prueba.spawnWithNoFreeWill(EntityType.PIG, new Vec3(6.9, Escenario.SUELO, 9.6));
        boolean[] desaparecio = {false};
        prueba.onEachTick(() -> {
            if (!desaparecio[0] && escenario.puertaAbierta(5, 8) && escenario.estaEn("nora", 5.5, 8.5)) {
                escenario.poblacion().usar(Datos.VACIOS, false);
                desaparecio[0] = true;
            }
        });
        prueba.succeedWhen(() -> {
            prueba.assertTrue(desaparecio[0], "Nora no cruzó la puerta");
            prueba.assertTrue(!escenario.puertaAbierta(5, 8), "La puerta se quedó abierta");
        });
    }

    /** Aparece justo cuando le toca cruzar una puerta que está cerrada, con techo encima. */
    @GameTest(template = PATIO, batch = "umbral", timeoutTicks = 200)
    public static void apareceEnLaPuertaYNoEnElTecho(GameTestHelper prueba) {
        var escenario = conQuienSale(prueba, "@5.5,3.5", "@5.5,14.5");
        Vecino vecina = escenario.poblacion().vecino("nora");
        long hora = Hora.aTicks("7:00");
        while (vecina.dondeLeToca(hora, 1).z < escenario.en(5.5, 8.5).z) {
            hora++;
        }
        long enLaPuerta = hora;
        prueba.onEachTick(() -> {
            if (vecina.cuerpo() == null) {
                escenario.nivel.setDayTime(enLaPuerta);
            }
            escenario.revisarAltura(0.05);
        });
        prueba.succeedWhen(() -> {
            prueba.assertTrue(escenario.estaEn("nora", 5.5, 14.5), "Nora no llegó");
            prueba.assertTrue(!escenario.puertaAbierta(5, 8), "Dejó la puerta abierta");
        });
    }

    @GameTest(template = PATIO, batch = "escalones", timeoutTicks = 300)
    public static void subeYBajaBloquesEnteros(GameTestHelper prueba) {
        revisarEscalones(prueba, 11.5, 18.5);
    }

    /** De lejos camina cada 3 ticks, con pasos más largos. */
    @GameTest(template = PATIO, batch = "escalones_lejos", timeoutTicks = 300)
    public static void deLejosTambienSubeBloquesEnteros(GameTestHelper prueba) {
        revisarEscalones(prueba, 58.5, 11.5);
    }

    /** Pasa por encima de dos lomas, una de bloques enteros y otra de escaleras, sin rodearlas ni saltarse un pedazo. */
    private static void revisarEscalones(GameTestHelper prueba, double jugadorX, double jugadorZ) {
        var escenario = Escenario.conCaminante(prueba);
        int[] enteros = {1, 2, 2, 3, 2, 1};
        for (int i = 0; i < enteros.length; i++) {
            franja(escenario, 5 + i, enteros[i], Blocks.STONE.defaultBlockState());
        }
        BlockState escalera = Blocks.STONE_STAIRS.defaultBlockState();
        for (int alto = 1; alto <= 3; alto++) {
            franja(escenario, 11 + alto, alto, escalera.setValue(StairBlock.FACING, Direction.EAST));
            franja(escenario, 18 - alto, alto, escalera.setValue(StairBlock.FACING, Direction.WEST));
        }
        escenario.jugador(jugadorX, jugadorZ);
        double[] cima = {0};
        Vec3[] antes = {null};
        prueba.onEachTick(() -> {
            NpcEntity nora = escenario.cuerpo("nora");
            if (nora == null) {
                return;
            }
            prueba.assertTrue(nora.getNavigation().isDone(), "Nora dio un rodeo en " + nora.position().subtract(escenario.en(0, 0)));
            prueba.assertTrue(antes[0] == null || antes[0].subtract(nora.position()).horizontalDistance() < 0.6,
                    "Nora se saltó un pedazo hasta " + nora.position().subtract(escenario.en(0, 0)));
            antes[0] = nora.position();
            cima[0] = Math.max(cima[0], nora.getY() - escenario.en(0, 0).y);
        });
        prueba.succeedWhen(() -> {
            prueba.assertTrue(escenario.estaEn("nora", 20.5, 11.5), "Nora no llegó");
            prueba.assertTrue(cima[0] == 3, "Nora no pasó por la cima, solo llegó a " + cima[0]);
        });
    }

    /** Una franja de norte a sur de ese alto, que termina en ese bloque. */
    private static void franja(Escenario escenario, int x, int alto, BlockState tope) {
        for (int z = 9; z <= 14; z++) {
            for (int y = 0; y < alto; y++) {
                escenario.poner(x, y, z, y == alto - 1 ? tope : Blocks.STONE.defaultBlockState());
            }
        }
    }

    /** Un camino de tierra es un poco más bajo que el pasto: cruzar su orilla no es un estorbo. */
    @GameTest(template = PATIO, batch = "orilla", timeoutTicks = 250)
    public static void cruzaLaOrillaDeUnCaminoSinBrincar(GameTestHelper prueba) {
        var escenario = Escenario.conCaminante(prueba, "@20.5,16.5");
        for (int x = 0; x < 23; x++) {
            for (int z = 0; z < 23; z++) {
                boolean camino = (x + z & 2) == 0;
                escenario.poner(x, -1, z, (camino ? Blocks.DIRT_PATH : Blocks.GRASS_BLOCK).defaultBlockState());
            }
        }
        escenario.jugador(11.5, 18.5);
        prueba.onEachTick(() -> {
            escenario.revisarAltura(0.05);
            NpcEntity nora = escenario.cuerpo("nora");
            prueba.assertTrue(nora == null || nora.getNavigation().isDone(), "Nora dio un rodeo sin que nada estorbara");
        });
        prueba.succeedWhen(() -> prueba.assertTrue(escenario.estaEn("nora", 20.5, 16.5), "Nora no llegó"));
    }
}
