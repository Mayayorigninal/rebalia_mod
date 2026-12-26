package rebalia.pruebas;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rebalia.mod.RebaliaMod;
import rebalia.mod.Registros;
import rebalia.mod.dialogo.Memoria;
import rebalia.mod.dialogo.Misiones;
import rebalia.mod.dialogo.Misiones.Estado;
import rebalia.mod.mercado.Caja;

/** Misiones de principio a fin, y sus premios. Aquí no está FTB Quests: se hace lo que él escribiría. */
@GameTestHolder(RebaliaMod.ID)
@PrefixGameTestTemplate(false)
public final class PruebasDeMisiones {
    private static final String PATIO = "patio";
    private static final String DIALOGO = """
            dialogo:
              hola:
                texto: Se apagó el faro.
                opciones:
                  - {texto: Voy, si: {mision: faro, estado: sin_empezar}, hacer: [{iniciar_mision: "#faro"}], ir_a: hola}
                  - {texto: Toma, si: {mision: faro}, hacer: [{quitar: "minecraft:coal[custom_data={faro:1b}]"}, {completar_mision: faro}, {pagar: 30, sin_tope: sí}], ir_a: hola}
                  - {texto: De nada, si: {mision: faro, estado: completada}, cerrar: sí}
            """;

    private PruebasDeMisiones() {
    }

    private static void comando(JugadorFalso quien, String comando) {
        // Como lo hace FTB Quests: el jugador lo ejecuta, con permiso de nivel 2.
        quien.server.getCommands().performPrefixedCommand(quien.createCommandSourceStack().withPermission(2).withSuppressedOutput(),
                "/rebalia mision " + comando.replace("{p}", quien.getGameProfile().getName()));
    }

    private static Estado estado(JugadorFalso quien) {
        return Misiones.estado(quien.getData(Registros.MEMORIA), "faro");
    }

    private static JugadorFalso nuevo(Escenario escenario) {
        var jugador = PruebasDelMercado.cliente(escenario, 0);
        jugador.setData(Registros.MEMORIA, new Memoria());
        return jugador;
    }

    @GameTest(template = PATIO, batch = "misiones")
    public static void cadaQuienLlevaLaSuya(GameTestHelper prueba) {
        var escenario = PruebasDelMercado.conTienda(prueba, DIALOGO);
        var ana = nuevo(escenario);
        var beto = nuevo(escenario);
        // El carbón que cuenta es el marcado, no cualquiera.
        ana.server.getCommands().performPrefixedCommand(ana.createCommandSourceStack().withPermission(2).withSuppressedOutput(),
                "/give @s minecraft:coal[custom_data={faro:1b},custom_name='\"Carbón del faro\"']");
        beto.getInventory().add(new ItemStack(Items.COAL));
        prueba.runAfterDelay(20, () -> {
            ana.hablarCon(escenario.cuerpo("nora"));
            ana.elegir(0);
            prueba.assertValueEqual(estado(ana), Estado.ACTIVA, "la misión de Ana");
            ana.elegir(0);
            prueba.assertValueEqual(estado(ana), Estado.COMPLETADA, "la misión de Ana");
            prueba.assertValueEqual(Caja.tiene(ana), 30L, "lo que cobró");
            prueba.assertValueEqual(ana.ventana.opciones().size(), 1, "La puede entregar otra vez");

            beto.hablarCon(escenario.cuerpo("nora"));
            prueba.assertValueEqual(estado(beto), Estado.SIN_EMPEZAR, "la misión de Beto");
            beto.elegir(0);
            prueba.assertTrue(beto.ventana.opciones().getFirst().motivo().isPresent(), "La entrega con un carbón cualquiera");
            beto.elegir(0);
            prueba.assertValueEqual(estado(beto), Estado.ACTIVA, "la misión de Beto");
            // La completó en FTB Quests, y el NPC se entera.
            comando(beto, "completar {p} faro");
            prueba.assertValueEqual(estado(beto), Estado.COMPLETADA, "la misión de Beto");
            comando(beto, "reiniciar {p} faro");
            prueba.assertValueEqual(estado(beto), Estado.SIN_EMPEZAR, "la misión de Beto");
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "premios")
    public static void elPremioSePagaUnaVezYElRepetibleRespetaElTope(GameTestHelper prueba) {
        var escenario = PruebasDelMercado.conTienda(prueba, DIALOGO);
        var ana = nuevo(escenario);
        comando(ana, "pagar {p} 500 faro");
        prueba.assertValueEqual(Caja.tiene(ana), 500L, "el premio");
        comando(ana, "reiniciar {p} faro");
        comando(ana, "pagar {p} 500 faro");
        prueba.assertValueEqual(Caja.tiene(ana), 500L, "Se pagó dos veces al reiniciar la misión");
        for (int i = 0; i < 4; i++) {
            comando(ana, "pagar {p} 90 pesca repetible");
        }
        prueba.assertValueEqual(Caja.tiene(ana), 800L, "el repetible debe pagar 90, 90, 90 y 30");
        prueba.succeed();
    }

    @GameTest(template = PATIO, batch = "premio_al_morir")
    public static void quienMuereAlTerminarlaTambienCobra(GameTestHelper prueba) {
        var escenario = PruebasDelMercado.conTienda(prueba, DIALOGO);
        var ana = nuevo(escenario);
        ana.setHealth(0);
        comando(ana, "pagar {p} 50 faro");
        comando(ana, "pagar {p} 50 faro");
        prueba.assertValueEqual(PruebasDelMercado.saldo(ana), 50L, "lo que llegó a su cuenta");
        prueba.succeed();
    }
}
