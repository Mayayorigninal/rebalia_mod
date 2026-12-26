package rebalia.pruebas;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rebalia.mod.RebaliaMod;
import rebalia.mod.Registros;
import rebalia.mod.charla.Cartero;
import rebalia.mod.dialogo.Cartas;

/** Una carta desde que la mandan hasta que se tira, con un jugador que intenta abrirla dos veces. */
@GameTestHolder(RebaliaMod.ID)
@PrefixGameTestTemplate(false)
public final class PruebasDeCartas {
    private static final String PATIO = "patio";

    private PruebasDeCartas() {
    }

    @GameTest(template = PATIO, batch = "cartas")
    public static void llegaAlDiaSiguienteYSoloDaUnaVez(GameTestHelper prueba) {
        var escenario = new Escenario(prueba, "12:00");
        escenario.escribir("caminos/patio.yml", "puntos:\n  centro: {en: @11.5,11.5, mira: 0}\n");
        escenario.escribir("npcs/nora.yml", """
                nombre: Nora
                agenda: [{hora: 6:00, hacer: esperar, en: centro}]
                dialogo:
                  hola:
                    texto: Hola.
                    opciones:
                      - {texto: Escríbeme, hacer: [{enviar_carta: gracias, en_dias: 1}], ir_a: hola}
                """);
        escenario.escribir("cartas/gracias.yml", "asunto: Gracias\ntexto: \"Para {jugador}, de {npc}.\"\nhacer: [{dar: minecraft:bread, cantidad: 2}]\n");
        escenario.cargar();
        var ana = PruebasDelMercado.cliente(escenario, 0);
        ana.setData(Registros.CARTAS, new Cartas());
        prueba.runAfterDelay(20, () -> {
            ana.hablarCon(escenario.cuerpo("nora"));
            ana.elegir(0);
            ana.elegir(0);
            Cartero.abrir(ana);
            Cartero.tocar(ana, 1, false);
        });
        prueba.runAfterDelay(22, () -> {
            prueba.assertTrue(ana.cartas.cartas().isEmpty(), "Vio la carta antes de que llegara");
            prueba.assertValueEqual(PruebasDelMercado.cuantos(ana, Items.BREAD), 0, "panes antes de que llegara");
            ana.mensajes.clear();
            ana.clics.clear();
            escenario.nivel.setDayTime(escenario.nivel.getDayTime() + 24_000);
        });
        BlockPos buzon = prueba.absolutePos(new BlockPos(13, 2, 13));
        prueba.runAfterDelay(70, () -> {
            prueba.assertValueEqual(ana.clics, List.of("/rebalia cartas"), "el aviso, una sola vez");
            prueba.assertValueEqual(ana.mensajes, List.of("Te llegó una carta de Nora. [Leer]"), "el aviso");
            escenario.nivel.setBlockAndUpdate(buzon, Registros.BUZON.get().defaultBlockState());
            ana.cartas = null;
            ana.tocar(buzon);
            prueba.assertTrue(ana.cartas != null && ana.cartas.abre(), "El buzón no las enseña");
            prueba.assertValueEqual(ana.cartas.cartas().size(), 1, "cartas");
            prueba.assertTrue(ana.cartas.cartas().getFirst().texto().isEmpty(), "Le mandó el texto sin abrirla");
            Cartero.tocar(ana, 1, true);
            Cartero.tocar(ana, 1, false);
            Cartero.tocar(ana, 1, false);
            prueba.assertValueEqual(PruebasDelMercado.cuantos(ana, Items.BREAD), 2, "panes");
        });
        prueba.runAfterDelay(74, () -> {
            prueba.assertValueEqual(ana.cartas.cartas().getFirst().texto().orElseThrow().getString(), "Para Falso0, de Nora.", "texto");
            ana.desconectar();
        });
        JugadorFalso[] vuelve = new JugadorFalso[1];
        prueba.runAfterDelay(80, () -> vuelve[0] = escenario.jugadorQueVuelve("Falso0", 11.5, 13.5));
        prueba.runAfterDelay(90, () -> {
            var cartas = vuelve[0].getData(Registros.CARTAS);
            prueba.assertTrue(cartas.todas().size() == 1 && cartas.todas().getFirst().leida(), "Al volver, la carta cambió: " + cartas.todas());
            Cartero.tocar(vuelve[0], 1, true);
            prueba.assertTrue(cartas.todas().isEmpty(), "No la tiró");
            prueba.succeed();
        });
    }
}
