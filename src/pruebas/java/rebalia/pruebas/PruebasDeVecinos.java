package rebalia.pruebas;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rebalia.mod.RebaliaMod;
import rebalia.mod.Registros;
import rebalia.mod.datos.Hora;
import rebalia.mod.entidad.NpcEntity;
import rebalia.mod.muestra.Muestra;
import rebalia.mod.poblacion.Archivador;
import rebalia.mod.poblacion.Vecino;

/** Los NPCs dentro del juego: su rutina, lo que hacen si algo estorba y los comandos para marcar caminos. */
@GameTestHolder(RebaliaMod.ID)
@PrefixGameTestTemplate(false)
public final class PruebasDeVecinos {
    private static final String PATIO = "patio";

    private PruebasDeVecinos() {
    }

    /** Va de un lado del patio al otro a las 7:00. */
    private static Escenario conCaminante(GameTestHelper prueba) {
        var escenario = new Escenario(prueba, "6:58");
        escenario.escribir("caminos/patio.yml", """
                puntos:
                  oeste: @2.5,11.5
                  este: @20.5,11.5
                caminos:
                  - [oeste, este]
                """);
        escenario.escribir("npcs/nora.yml", """
                nombre: Nora
                velocidad: 0.13
                agenda:
                  variacion: 0
                  horas:
                    - {hora: 7:00, hacer: esperar, en: este}
                    - {hora: 6:00, hacer: esperar, en: oeste}
                """);
        escenario.cargar();
        return escenario;
    }

    /** Una casita de 7×7 con cama, silla y puerta. La puerta queda en (5, 8) y da al patio. */
    private static void casa(Escenario escenario) {
        for (int x = 2; x <= 8; x++) {
            for (int z = 2; z <= 8; z++) {
                if (x == 2 || x == 8 || z == 2 || z == 8) {
                    for (int y = 0; y < 3; y++) {
                        poner(escenario, x, y, z, Blocks.OAK_PLANKS.defaultBlockState());
                    }
                }
            }
        }
        var puerta = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
        poner(escenario, 5, 0, 8, puerta);
        poner(escenario, 5, 1, 8, puerta.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        var cama = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        poner(escenario, 3, 0, 4, cama.setValue(BedBlock.PART, BedPart.FOOT));
        poner(escenario, 3, 0, 3, cama.setValue(BedBlock.PART, BedPart.HEAD));
        poner(escenario, 7, 0, 4, Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
    }

    private static void poner(Escenario escenario, int x, int y, int z,
                              net.minecraft.world.level.block.state.BlockState bloque) {
        escenario.nivel.setBlock(escenario.bloque(x, y, z), bloque, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static boolean puertaAbierta(Escenario escenario) {
        return escenario.nivel.getBlockState(escenario.bloque(5, 0, 8)).getValue(DoorBlock.OPEN);
    }

    @GameTest(template = PATIO, batch = "casa", timeoutTicks = 24500)
    public static void unDiaEnCasa(GameTestHelper prueba) {
        var escenario = new Escenario(prueba, "5:00");
        casa(escenario);
        escenario.escribir("caminos/patio.yml", """
                puntos:
                  cama: @4.5,4.5
                  mesa: @6.5,4.5
                  puerta: {en: @5.5,8.5, estrecho: sí}
                  taller: {en: @18.5,18.5, mira: 90}
                  cruce: @5.5,18.5
                caminos:
                  - [cama, puerta, cruce, taller]
                  - [mesa, puerta]
                  - [cama, mesa]
                """);
        escenario.escribir("agendas/taller.yml", """
                variacion: 0
                horas:
                  - {hora: 6:00, hacer: comer, en: mesa, mano: minecraft:bread}
                  - {hora: 7:00, hacer: trabajar, en: taller}
                  - {hora: 19:00, hacer: dormir, en: cama}
                """);
        escenario.escribir("npcs/teo.yml", "nombre: Teo\nagenda: taller\nmano: minecraft:iron_pickaxe\n");
        escenario.cargar();
        escenario.jugador(12.5, 12.5);
        boolean[] abrio = new boolean[1];
        prueba.onEachTick(() -> abrio[0] |= puertaAbierta(escenario));
        a(escenario, "5:30", () -> prueba.assertTrue(escenario.cuerpo("teo").getPose() == Pose.SLEEPING
                && escenario.cuerpo("teo").getMainHandItem().isEmpty(), "A las 5:30 debía dormir con las manos vacías"));
        a(escenario, "6:30", () -> prueba.assertTrue(escenario.cuerpo("teo").estaSentado()
                && escenario.cuerpo("teo").getMainHandItem().is(Items.BREAD), "A las 6:30 debía comer sentado"));
        a(escenario, "8:00", () -> {
            prueba.assertTrue(abrio[0], "No abrió la puerta para salir");
            prueba.assertTrue(!puertaAbierta(escenario), "Dejó la puerta abierta");
            prueba.assertTrue(escenario.estaEn("teo", 18.5, 18.5), "A las 8:00 debía estar en el taller");
            prueba.assertTrue(escenario.cuerpo("teo").getMainHandItem().is(Items.IRON_PICKAXE), "Le falta su pico");
        });
        a(escenario, "20:00", () -> {
            prueba.assertTrue(escenario.cuerpo("teo").getPose() == Pose.SLEEPING, "A las 20:00 debía dormir");
            prueba.assertTrue(!puertaAbierta(escenario), "Dejó la puerta abierta al volver");
            BlockPos cama = escenario.bloque(3, 0, 3);
            prueba.assertTrue(cama.equals(escenario.cuerpo("teo").getSleepingPos().orElse(null)), "No está en su cama");
            prueba.succeed();
        });
    }

    /** Hace algo cuando el reloj del mundo llegue a esa hora. */
    private static void a(Escenario escenario, String hora, Runnable accion) {
        long falta = Math.floorMod(Hora.aTicks(hora) - escenario.nivel.getDayTime(), (long) Hora.DIA);
        escenario.prueba.runAfterDelay(falta, accion);
    }

    @GameTest(template = PATIO, batch = "obstaculo", timeoutTicks = 800)
    public static void rodeaLoQueTapaElCamino(GameTestHelper prueba) {
        var escenario = conCaminante(prueba);
        for (int z = 9; z <= 14; z++) {
            poner(escenario, 11, 0, z, Blocks.STONE.defaultBlockState());
            poner(escenario, 11, 1, z, Blocks.STONE.defaultBlockState());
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

    /** Una persona que sale de la casita por esos puntos. */
    private static Escenario conQuienSale(GameTestHelper prueba, String adentro, String afuera) {
        var escenario = new Escenario(prueba, "6:58");
        casa(escenario);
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

    @GameTest(template = PATIO, batch = "diagonal", timeoutTicks = 200)
    public static void cruzaDeFrenteUnaPuertaMarcadaEnDiagonal(GameTestHelper prueba) {
        var escenario = conQuienSale(prueba, "@7.5,7.5", "@10.5,9.6");
        prueba.onEachTick(() -> {
            NpcEntity nora = escenario.cuerpo("nora");
            if (nora != null && nora.caminante().vaCaminando()) {
                prueba.assertTrue(escenario.nivel.noBlockCollision(nora, nora.getBoundingBox().deflate(0.1, 0, 0.1).move(0, 0.05, 0)),
                        "Nora atravesó la pared en " + nora.position().subtract(escenario.en(0, 0)));
            }
        });
        prueba.succeedWhen(() -> prueba.assertTrue(escenario.estaEn("nora", 10.5, 9.6), "Nora no llegó"));
    }

    @GameTest(template = PATIO, batch = "mudanza", timeoutTicks = 500)
    public static void rodeaUnEstorboYAunAsiAbreLaPuerta(GameTestHelper prueba) {
        var escenario = conQuienSale(prueba, "@5.5,3.5", "@5.5,14.5");
        // Alguien dejó dos muebles entre su lugar y la puerta.
        for (int x = 4; x <= 5; x++) {
            poner(escenario, x, 0, 6, Blocks.BOOKSHELF.defaultBlockState());
            poner(escenario, x, 1, 6, Blocks.BOOKSHELF.defaultBlockState());
        }
        prueba.succeedWhen(() -> {
            prueba.assertTrue(escenario.estaEn("nora", 5.5, 14.5), "Nora no llegó");
            prueba.assertTrue(!puertaAbierta(escenario), "Dejó la puerta abierta");
        });
    }

    @GameTest(template = PATIO, batch = "estorbo", timeoutTicks = 400)
    public static void leDaLaVueltaAlJugadorParado(GameTestHelper prueba) {
        var escenario = conCaminante(prueba);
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

    @GameTest(template = PATIO, batch = "aparecer", timeoutTicks = 400)
    public static void soloTieneCuerpoSiHayAlguienCerca(GameTestHelper prueba) {
        var escenario = conCaminante(prueba);
        Vecino nora = escenario.poblacion().vecino("nora");
        prueba.runAfterDelay(100, () -> {
            prueba.assertTrue(nora.cuerpo() == null, "Nadie la ve y aun así tiene cuerpo");
            escenario.jugador(11.5, 18.5);
        });
        prueba.runAfterDelay(125, () -> {
            prueba.assertTrue(nora.cuerpo() != null, "Hay un jugador cerca y no apareció");
            var toca = nora.dondeLeToca(escenario.nivel.getDayTime(), 1);
            double lejos = nora.cuerpo().position().distanceTo(new Vec3(toca.x, toca.y, toca.z));
            prueba.assertTrue(nora.cuerpo().caminante().vaCaminando() && lejos < 1, "Apareció a " + lejos + " de su lugar");
            prueba.assertTrue(!nora.cuerpo().shouldBeSaved(), "Se guardaría en el mundo");
            nora.cuerpo().discard();
        });
        prueba.runAfterDelay(150, () -> {
            prueba.assertTrue(nora.cuerpo() != null, "La borraron y no volvió");
            Vec3 lejos = escenario.en(11.5, 120);
            escenario.jugador(lejos);
            JugadorFalso jugador = (JugadorFalso) escenario.nivel.players().getFirst();
            jugador.llevar(lejos.x, lejos.y, lejos.z);
        });
        prueba.runAfterDelay(175, () -> {
            prueba.assertTrue(nora.cuerpo() == null, "Ya nadie la ve y sigue teniendo cuerpo");
            prueba.assertTrue(escenario.nivel.getEntities(Registros.NPC.get(), npc -> true).isEmpty(), "Quedó un cuerpo suelto");
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "molestar", timeoutTicks = 200)
    public static void nadieLeCambiaElNombreNiLeQuitaSusCosas(GameTestHelper prueba) {
        var escenario = conCaminante(prueba);
        JugadorFalso jugador = escenario.jugador(4.5, 11.5);
        prueba.runAfterDelay(20, () -> {
            NpcEntity nora = escenario.cuerpo("nora");
            var etiqueta = new ItemStack(Items.NAME_TAG);
            etiqueta.set(DataComponents.CUSTOM_NAME, Component.literal("Otra"));
            for (ItemStack objeto : new ItemStack[] {etiqueta, new ItemStack(Items.LEAD), new ItemStack(Items.SHEARS)}) {
                jugador.setItemInHand(InteractionHand.MAIN_HAND, objeto);
                var resultado = nora.interactAt(jugador, Vec3.ZERO, InteractionHand.MAIN_HAND);
                if (!resultado.consumesAction()) {
                    jugador.interactOn(nora, InteractionHand.MAIN_HAND);
                }
            }
            jugador.attack(nora);
            prueba.assertTrue("Nora".equals(nora.getName().getString()), "Ahora se llama " + nora.getName().getString());
            prueba.assertTrue(!nora.isLeashed(), "La amarraron");
            prueba.assertTrue(nora.getHealth() == nora.getMaxHealth(), "Le hicieron daño");
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "marcar", timeoutTicks = 1500)
    public static void unCaminoSeMarcaCaminando(GameTestHelper prueba) {
        var escenario = new Escenario(prueba, "6:58");
        casa(escenario);
        JugadorFalso jugador = escenario.jugador(5.5, 5.5);
        escenario.comando(jugador, "rebalia camino editar patio");
        escenario.comando(jugador, "rebalia camino grabar cuarto");
        // El jugador abre la puerta, sale, dobla la esquina y llega al otro lado del patio.
        ((DoorBlock) Blocks.OAK_DOOR).setOpen(jugador, escenario.nivel,
                escenario.nivel.getBlockState(escenario.bloque(5, 0, 8)), escenario.bloque(5, 0, 8), true);
        double[][] esquinas = {{5.5, 5.5}, {5.4, 12}, {20, 12.3}};
        int fin = andar(escenario, jugador, esquinas);
        prueba.runAfterDelay(fin + 2, () -> {
            escenario.comando(jugador, "rebalia camino terminar fuente");
            prueba.assertTrue(jugador.dijeron("Camino guardado"), "Respondió: " + jugador.mensajes);
            var caminos = escenario.poblacion().datos().caminos();
            prueba.assertTrue(caminos.ruta("cuarto", "fuente") != null, "No quedó un camino completo");
            prueba.assertTrue(caminos.puntos().size() <= 5, "Demasiados puntos: " + caminos.nombres());
            prueba.assertTrue(caminos.puntos().stream().anyMatch(p -> p.estrecho()), "No marcó la puerta");
            escenario.comando(jugador, "rebalia camino borrar cuarto");
            prueba.assertTrue(escenario.poblacion().datos().caminos().punto("cuarto") == null, "No borró el punto");
            escenario.comando(jugador, "rebalia camino deshacer");
            prueba.assertTrue(escenario.poblacion().datos().caminos().ruta("cuarto", "fuente") != null, "No deshizo");
            escenario.escribir("npcs/nora.yml", """
                    nombre: Nora
                    agenda:
                      variacion: 0
                      horas:
                        - {hora: 12:00, hacer: esperar, en: fuente}
                        - {hora: 6:00, hacer: esperar, en: cuarto}
                    """);
            escenario.cargar();
            escenario.comando(jugador, "rebalia camino borrar cuarto");
            prueba.assertTrue(jugador.dijeron("agenda de Nora"), "Dejó borrar un punto en uso: " + jugador.mensajes);
            escenario.comando(jugador, "rebalia camino listo");
            // Quien camina ahora es Nora, por lo que marcó el jugador.
            escenario.nivel.setDayTime(Hora.aTicks("12:00") - 40);
            prueba.succeedWhen(() -> prueba.assertTrue(escenario.estaEn("nora", 20, 12.3), "Nora no llegó por ese camino"));
        });
    }

    /** Camina por esas esquinas a paso de jugador. Devuelve cuántos ticks tarda. */
    private static int andar(Escenario escenario, JugadorFalso jugador, double[][] esquinas) {
        List<Vec3> pasos = new ArrayList<>();
        for (int i = 1; i < esquinas.length; i++) {
            Vec3 a = escenario.en(esquinas[i - 1][0], esquinas[i - 1][1]);
            Vec3 b = escenario.en(esquinas[i][0], esquinas[i][1]);
            int ticks = (int) (a.distanceTo(b) / 0.2);
            for (int paso = 1; paso <= ticks; paso++) {
                pasos.add(a.lerp(b, (double) paso / ticks));
            }
        }
        for (int i = 0; i < pasos.size(); i++) {
            Vec3 paso = pasos.get(i);
            escenario.prueba.runAfterDelay(i + 1, () -> jugador.llevar(paso.x, paso.y, paso.z));
        }
        return pasos.size();
    }

    /** El pueblo de prueba completo durante un día, visto por un jugador parado y otro que camina. */
    @GameTest(template = PATIO, batch = "pueblo", timeoutTicks = 26000)
    public static void unDiaEnElPueblo(GameTestHelper prueba) throws IOException {
        var escenario = new Escenario(prueba, "5:00");
        Vec3 centro = escenario.en(11.5, 200).add(0, -1, 0);
        Muestra.crear(escenario.nivel, BlockPos.containing(centro), 60, Archivador.carpeta());
        escenario.cargar();
        prueba.assertTrue(Files.exists(Archivador.carpeta().resolve("caminos/prueba.yml")), "No escribió los caminos");
        escenario.jugador(centro.add(0, 0, 8));
        double lado = 21;
        escenario.jugador(centro.add(-lado, 0, -lado)).recorrer(new double[][] {{centro.x - lado, centro.z - lado},
            {centro.x + lado, centro.z - lado}, {centro.x + lado, centro.z + lado}, {centro.x - lado, centro.z + lado}});
        var vigilante = new Vigilante();
        prueba.onEachTick(() -> vigilante.revisar(escenario.poblacion()));
        a(escenario, "23:30", () -> {
            var visibles = escenario.poblacion().vecinos().stream().filter(vecino -> vecino.cuerpo() != null).toList();
            prueba.assertTrue(visibles.size() > 40, "Solo se ven " + visibles.size());
            for (Vecino vecino : visibles) {
                boolean duerme = vecino.cuerpo().getPose() == Pose.SLEEPING && vecino.cuerpo().getSleepingPos().isPresent();
                boolean ronda = vecino.ficha().titulo().contains("Guardia");
                prueba.assertTrue(duerme || ronda, vecino.ficha().id() + " no está en su cama a las 23:30");
            }
        });
        prueba.runAfterDelay(24000, () -> {
            prueba.assertTrue(vigilante.todoBien(), "Durante el día: " + vigilante.resumen());
            prueba.succeed();
        });
    }
}
