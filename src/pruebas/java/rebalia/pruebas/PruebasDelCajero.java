package rebalia.pruebas;

import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rebalia.mod.RebaliaMod;
import rebalia.mod.Registros;
import rebalia.mod.mercado.Caja;
import rebalia.mod.mercado.RedDelMercado.Orden;

/** Guardar, sacar, cambiar y mandar dinero, y corregirlo por comando. */
@GameTestHolder(RebaliaMod.ID)
@PrefixGameTestTemplate(false)
public final class PruebasDelCajero {
    private static final String PATIO = "patio";

    private PruebasDelCajero() {
    }

    @GameTest(template = PATIO, batch = "cajero")
    public static void elCajeroCambiaYGuarda(GameTestHelper prueba) {
        var escenario = PruebasDelMercado.conTienda(prueba, "tienda: puesto\n");
        var ana = PruebasDelMercado.cliente(escenario, 0, 30, 5, 2, 1);
        escenario.poner(11, 0, 14, Registros.CAJERO.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
        prueba.runAfterDelay(20, () -> {
            ana.tocar(escenario.bloque(11, 0, 14));
        });
        prueba.runAfterDelay(22, () -> {
            prueba.assertValueEqual(ana.cajero.encima(), 1280L, "encima");
            ana.usarCajero(Orden.DEPOSITAR, 1280, "");
            prueba.assertValueEqual(PruebasDelMercado.monedas(ana), List.of(0, 0, 0, 0), "depositó todo");
            prueba.assertValueEqual(PruebasDelMercado.saldo(ana), 1280L, "cuenta");
            ana.usarCajero(Orden.DEPOSITAR, 1, "");
            ana.usarCajero(Orden.RETIRAR, 1281, "");
            ana.usarCajero(Orden.RETIRAR, 0, "");
            ana.usarCajero(Orden.RETIRAR, -500, "");
            ana.usarCajero(Orden.DEPOSITAR, -500, "");
            ana.usarCajero(Orden.RETIRAR, Long.MIN_VALUE, "");
            ana.usarCajero(Orden.PARTIR, Long.MAX_VALUE, "");
            ana.usarCajero(Orden.PARTIR, 0, "");
            ana.usarCajero(Orden.PARTIR, 2, "");
            prueba.assertValueEqual(PruebasDelMercado.saldo(ana), 1280L, "pidió lo que no podía");
            ana.usarCajero(Orden.RETIRAR, 1234, "");
            prueba.assertValueEqual(PruebasDelMercado.monedas(ana), List.of(4, 3, 2, 1), "retiro");
            ana.usarCajero(Orden.PARTIR, 3, "");
            prueba.assertValueEqual(PruebasDelMercado.monedas(ana), List.of(4, 3, 12, 0), "una de 1,000 en diez de 100");
            ana.usarCajero(Orden.JUNTAR, 0, "");
            prueba.assertValueEqual(PruebasDelMercado.monedas(ana), List.of(4, 3, 2, 1), "juntar");
            ana.usarCajero(Orden.DEPOSITAR, 500, "");
            prueba.assertValueEqual(PruebasDelMercado.saldo(ana), 546L, "deposita con cambio");
            prueba.assertValueEqual(Caja.tiene(ana), 1280L, "total");
            escenario.poner(11, 0, 14, Blocks.AIR.defaultBlockState());
            prueba.assertTrue(ana.usarCajero(Orden.RETIRAR, 1, "") == null, "Usó un cajero que ya no está");
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "mandar", timeoutTicks = 300)
    public static void mandarLeLlegaAunqueNoEste(GameTestHelper prueba) {
        var escenario = PruebasDelMercado.conTienda(prueba, "tienda: cajero\n");
        var ana = PruebasDelMercado.cliente(escenario, 1000);
        var beto = PruebasDelMercado.cliente(escenario, 0);
        JugadorFalso[] vuelve = new JugadorFalso[1];
        prueba.runAfterDelay(20, () -> {
            ana.hablarCon(escenario.cuerpo("nora"));
            prueba.assertTrue(ana.cajero.conocidos().contains("Falso1"), "No ofrece mandarle a Beto");
            ana.usarCajero(Orden.MANDAR, 100, "falso1");
            prueba.assertValueEqual(PruebasDelMercado.saldo(ana), 900L, "salió de la cuenta de Ana");
            prueba.assertValueEqual(PruebasDelMercado.saldo(beto), 100L, "llegó a la de Beto");
            prueba.assertTrue(beto.dijeron("Falso0 te mandó 100 monedas"), "No le avisaron: " + beto.mensajes);
            prueba.assertTrue(ana.usarCajero(Orden.MANDAR, 100, "Falso1").startsWith("Espera"), "Mandó dos en el mismo momento");
        });
        prueba.runAfterDelay(50, () -> {
            ana.usarCajero(Orden.MANDAR, 100, "Falso0");
            ana.usarCajero(Orden.MANDAR, 100, "Nadie");
            ana.usarCajero(Orden.MANDAR, 901, "Falso1");
            ana.usarCajero(Orden.MANDAR, -5, "Falso1");
            prueba.assertValueEqual(PruebasDelMercado.saldo(ana), 900L, "mandó lo que no debía");
            beto.desconectar();
            ana.usarCajero(Orden.MANDAR, 50, "Falso1");
            prueba.assertValueEqual(PruebasDelMercado.saldo(ana), 850L, "manda a quien no está");
            escenario.comando(ana, "rebalia dinero dar Falso1 7");
            prueba.assertTrue(ana.dijeron("cuando entre"), "dar a quien no está: " + ana.mensajes);
        });
        prueba.runAfterDelay(60, () -> vuelve[0] = escenario.jugadorQueVuelve("Falso1", 11.5, 13.5));
        prueba.runAfterDelay(70, () -> {
            prueba.assertValueEqual(PruebasDelMercado.saldo(vuelve[0]), 157L, "lo recibe al entrar");
            prueba.assertValueEqual(RebaliaMod.mercado().buzon().pendientes().size(), 2, "espera a que se guarde su archivo");
            vuelve[0].desconectar();
            prueba.assertValueEqual(RebaliaMod.mercado().buzon().pendientes().size(), 0, "ya está a salvo");
            vuelve[0] = escenario.jugadorQueVuelve("Falso1", 11.5, 13.5);
            prueba.assertValueEqual(PruebasDelMercado.saldo(vuelve[0]), 157L, "no se cobra dos veces");
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "comando_dinero")
    public static void elComandoCorrigeLaCuenta(GameTestHelper prueba) {
        var escenario = PruebasDelMercado.conTienda(prueba, "tienda: puesto\n");
        var ana = PruebasDelMercado.cliente(escenario, 10, 5);
        escenario.comando(ana, "rebalia dinero dar Falso0 90");
        prueba.assertValueEqual(PruebasDelMercado.saldo(ana), 100L, "dar");
        escenario.comando(ana, "rebalia dinero quitar Falso0 200");
        prueba.assertValueEqual(PruebasDelMercado.saldo(ana), 100L, "quitar de más");
        escenario.comando(ana, "rebalia dinero quitar Falso0 1");
        prueba.assertValueEqual(PruebasDelMercado.saldo(ana), 99L, "quitar");
        escenario.comando(ana, "rebalia dinero poner Falso0 500");
        prueba.assertValueEqual(PruebasDelMercado.saldo(ana), 500L, "poner");
        escenario.comando(ana, "rebalia dinero ver Falso0");
        prueba.assertTrue(ana.dijeron("500 monedas en su cuenta y 5 encima"), ana.mensajes.toString());
        escenario.comando(ana, "rebalia dinero ver Nadie");
        prueba.assertTrue(ana.dijeron("ha entrado"), ana.mensajes.toString());
        prueba.succeed();
    }
}
