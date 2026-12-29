package rebalia.pruebas;

import java.io.IOException;
import java.nio.file.Files;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rebalia.mod.RebaliaMod;
import rebalia.mod.Registros;
import rebalia.mod.entidad.NpcEntity;
import rebalia.mod.muestra.Muestra;
import rebalia.mod.poblacion.Archivador;
import rebalia.mod.poblacion.Vecino;
import rebalia.mod.social.Vecindario;

/** La vida de los NPCs: su rutina, cuándo tienen cuerpo y qué pasa si alguien los molesta. */
@GameTestHolder(RebaliaMod.ID)
@PrefixGameTestTemplate(false)
public final class PruebasDeVecinos {
    private static final String PATIO = "patio";

    private PruebasDeVecinos() {
    }

    @GameTest(template = PATIO, batch = "casa", timeoutTicks = 24500)
    public static void unDiaEnCasa(GameTestHelper prueba) {
        var escenario = new Escenario(prueba, "5:00");
        escenario.casa();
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
        prueba.onEachTick(() -> abrio[0] |= escenario.puertaAbierta(5, 8));
        escenario.a("5:30", () -> prueba.assertTrue(escenario.cuerpo("teo").getPose() == Pose.SLEEPING
                && escenario.cuerpo("teo").getMainHandItem().isEmpty(), "A las 5:30 debía dormir con las manos vacías"));
        escenario.a("6:30", () -> prueba.assertTrue(escenario.cuerpo("teo").estaSentado()
                && escenario.cuerpo("teo").getMainHandItem().is(Items.BREAD), "A las 6:30 debía comer sentado"));
        escenario.a("8:00", () -> {
            prueba.assertTrue(abrio[0], "No abrió la puerta para salir");
            prueba.assertTrue(!escenario.puertaAbierta(5, 8), "Dejó la puerta abierta");
            prueba.assertTrue(escenario.estaEn("teo", 18.5, 18.5), "A las 8:00 debía estar en el taller");
            prueba.assertTrue(escenario.cuerpo("teo").getMainHandItem().is(Items.IRON_PICKAXE), "Le falta su pico");
        });
        escenario.a("20:00", () -> {
            prueba.assertTrue(escenario.cuerpo("teo").getPose() == Pose.SLEEPING, "A las 20:00 debía dormir");
            prueba.assertTrue(!escenario.puertaAbierta(5, 8), "Dejó la puerta abierta al volver");
            BlockPos cama = escenario.bloque(3, 0, 3);
            prueba.assertTrue(cama.equals(escenario.cuerpo("teo").getSleepingPos().orElse(null)), "No está en su cama");
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "cama", timeoutTicks = 200)
    public static void suCamaEsSuyaMientrasDuerme(GameTestHelper prueba) {
        var escenario = new Escenario(prueba, "23:00");
        escenario.casa();
        escenario.escribir("caminos/patio.yml", "puntos:\n  cama: @4.5,4.5\n");
        escenario.escribir("npcs/nora.yml", "nombre: Nora\nagenda:\n  horas:\n    - {hora: 20:00, hacer: dormir, en: cama}\n");
        escenario.cargar();
        JugadorFalso jugador = escenario.jugador(5.5, 5.5);
        jugador.setGameMode(GameType.SURVIVAL);
        BlockPos almohada = escenario.bloque(3, 0, 3);
        prueba.runAfterDelay(20, () -> {
            NpcEntity nora = escenario.cuerpo("nora");
            prueba.assertTrue(almohada.equals(nora.getSleepingPos().orElse(null)), "Nora no se acostó en la cama");
            jugador.tocar(escenario.bloque(3, 0, 4));
            prueba.assertTrue(jugador.dijeron("Ahí duerme Nora") && !jugador.isSleeping(), "Respondió: " + jugador.mensajes);
            prueba.assertTrue(jugador.getRespawnPosition() == null, "La cama quedó como punto de reaparición del jugador");
            escenario.nivel.destroyBlock(almohada, false);
        });
        prueba.runAfterDelay(40, () -> {
            NpcEntity nora = escenario.cuerpo("nora");
            prueba.assertTrue(nora.getPose() == Pose.SLEEPING && nora.getSleepingPos().isEmpty(), "Sigue acostada en el aire");
            escenario.revisarAltura(0.05);
            escenario.poner(4, -1, 4, Blocks.AIR.defaultBlockState());
        });
        prueba.runAfterDelay(60, () -> {
            double y = escenario.cuerpo("nora").position().subtract(escenario.en(0, 0)).y;
            prueba.assertTrue(y < -0.9, "Le quitaron el piso y sigue a la misma altura: " + y);
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "aparecer", timeoutTicks = 400)
    public static void soloTieneCuerpoSiHayAlguienCerca(GameTestHelper prueba) {
        var escenario = Escenario.conCaminante(prueba);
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
        var escenario = Escenario.conCaminante(prueba);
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
        escenario.a("12:00", () -> {
            // Con tanta gente se ve si algo falla al escoger quién contesta.
            for (int i = 0; i < 100; i++) {
                Vecindario.publicaAlguien(prueba.getLevel().getServer());
            }
        });
        escenario.a("23:30", () -> {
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
