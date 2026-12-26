package rebalia.pruebas;

import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rebalia.mod.RebaliaMod;
import rebalia.mod.Registros;
import rebalia.mod.dinero.Cuenta;
import rebalia.mod.mercado.Caja;
import rebalia.mod.mercado.RedDelMercado.Orden;

/** Comprar, vender y el cajero, con jugadores que hacen trampa. */
@GameTestHolder(RebaliaMod.ID)
@PrefixGameTestTemplate(false)
public final class PruebasDelMercado {
    private static final String PATIO = "patio";
    private static final String PAN = "vende 1 minecraft:bread";
    private static final String PASTEL = "vende 1 minecraft:cake";
    private static final String TRIGO = "compra 16 minecraft:wheat";
    private static final String PICO = "compra 1 minecraft:iron_pickaxe";
    private static final String CAJA = "compra 1 minecraft:shulker_box";

    private PruebasDelMercado() {
    }

    /** Nora, quieta en medio del patio, con su tienda. */
    private static Escenario conTienda(GameTestHelper prueba, String deNora) {
        var escenario = new Escenario(prueba, "12:00");
        escenario.escribir("caminos/patio.yml", "puntos:\n  centro: {en: @11.5,11.5, mira: 0}\n");
        escenario.escribir("npcs/nora.yml", "nombre: Nora\nagenda: [{hora: 6:00, hacer: esperar, en: centro}]\n" + deNora);
        escenario.escribir("tiendas/puesto.yml", """
                nombre: El puesto
                tope: 100
                vende:
                  - {objeto: minecraft:bread, precio: 3}
                  - {objeto: minecraft:cake, precio: 40, hay: 5, surte: 2}
                  - {objeto: minecraft:clock, precio: 40, si: {nivel: 30}, motivo: "Para gente con experiencia"}
                  - {objeto: minecraft:compass, precio: 40, si: {nivel: 30}}
                compra:
                  - {objeto: minecraft:wheat, cantidad: 16, paga: 30}
                  - {objeto: minecraft:iron_pickaxe, paga: 5}
                  - {objeto: minecraft:shulker_box, paga: 5, cualquiera: sí}
                """);
        escenario.cargar();
        RebaliaMod.mercado().surtir("puesto");
        return escenario;
    }

    private static JugadorFalso cliente(Escenario escenario, long saldo, int... monedas) {
        var jugador = escenario.jugador(11.5, 13.5);
        jugador.getInventory().clearContent();
        jugador.setData(Registros.CUENTA, new Cuenta());
        jugador.getData(Registros.CUENTA).poner(saldo);
        for (int i = 0; i < monedas.length; i++) {
            jugador.getInventory().add(new ItemStack(Registros.MONEDAS.get(i).get(), monedas[i]));
        }
        return jugador;
    }

    private static int cuantos(ServerPlayer jugador, Item objeto) {
        return jugador.getInventory().countItem(objeto);
    }

    private static List<Integer> monedas(ServerPlayer jugador) {
        return IntStream.range(0, 4).map(i -> cuantos(jugador, Registros.MONEDAS.get(i).get())).boxed().toList();
    }

    private static long saldo(ServerPlayer jugador) {
        return jugador.getData(Registros.CUENTA).saldo();
    }

    @GameTest(template = PATIO, batch = "comprar")
    public static void cobraLoDeEncimaDaCambioYDespuesLaCuenta(GameTestHelper prueba) {
        var escenario = conTienda(prueba, "tienda: puesto\n");
        var ana = cliente(escenario, 100, 0, 0, 1);
        prueba.runAfterDelay(20, () -> {
            ana.hablarCon(escenario.cuerpo("nora"));
            prueba.assertValueEqual(ana.tienda.nombre(), "El puesto", "nombre");
            prueba.assertValueEqual(ana.tienda.ofertas().size(), 6, "La brújula no se debe ver, y el reloj sí");
            prueba.assertTrue(ana.tienda.ofertas().get(2).motivo().isPresent(), "No dice por qué no vende el reloj");
            ana.tratar(PAN, 11);
            prueba.assertValueEqual(cuantos(ana, Items.BREAD), 11, "panes");
            prueba.assertValueEqual(monedas(ana), List.of(7, 6, 0, 0), "cambio de 100 al gastar 33");
            prueba.assertValueEqual(saldo(ana), 100L, "la cuenta no se toca si alcanza con lo de encima");
            ana.tratar(PASTEL, 2);
            prueba.assertValueEqual(monedas(ana), List.of(0, 0, 0, 0), "se gastó lo de encima");
            prueba.assertValueEqual(saldo(ana), 87L, "y lo que faltaba salió de la cuenta");
            prueba.assertValueEqual(ana.tratar(PASTEL, 3), "No te alcanza", "sin dinero");
            prueba.assertValueEqual(cuantos(ana, Items.CAKE), 2, "pasteles");
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "sin_espacio")
    public static void sinEspacioNoCobraYLoQueNoCabeVaALaCuenta(GameTestHelper prueba) {
        var escenario = conTienda(prueba, "tienda: puesto\n");
        var ana = cliente(escenario, 0, 0, 0, 0, 1);
        for (int i = 1; i < 36; i++) {
            ana.getInventory().items.set(i, new ItemStack(i == 1 ? Items.WHEAT : Items.STONE, 64));
        }
        prueba.runAfterDelay(20, () -> {
            ana.hablarCon(escenario.cuerpo("nora"));
            // La moneda que paga deja un lugar libre: ahí cabe el pan, y el cambio va a la cuenta.
            ana.tratar(PAN, 64);
            prueba.assertValueEqual(cuantos(ana, Items.BREAD), 64, "panes");
            prueba.assertValueEqual(saldo(ana), 808L, "cambio");
            prueba.assertTrue(ana.tratar(PAN, 1).startsWith("No te cabe"), "Le vendió sin espacio");
            prueba.assertValueEqual(saldo(ana), 808L, "cobró algo que no entregó");
            // Vende 16 de 64: no se libera ningún lugar.
            ana.tratar(TRIGO, 1);
            prueba.assertValueEqual(cuantos(ana, Items.WHEAT), 48, "trigo");
            prueba.assertValueEqual(saldo(ana), 838L, "lo que no cabe en monedas va a la cuenta");
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "existencias")
    public static void loQueSeAcabaSeAcabaParaTodosYSeSurteAlDiaSiguiente(GameTestHelper prueba) {
        var escenario = conTienda(prueba, "tienda: puesto\n");
        var ana = cliente(escenario, 5000);
        var beto = cliente(escenario, 5000);
        prueba.runAfterDelay(20, () -> {
            ana.hablarCon(escenario.cuerpo("nora"));
            beto.hablarCon(escenario.cuerpo("nora"));
            ana.tratar(PASTEL, 4);
            prueba.assertTrue(beto.tratar(PASTEL, 2).startsWith("Solo se puede 1 vez"), "Vendió más de lo que había");
            beto.tratar(PASTEL, 1);
            prueba.assertValueEqual(beto.tratar(PASTEL, 1), "Se acabó", "sin pasteles");
            prueba.assertValueEqual(cuantos(ana, Items.CAKE) + cuantos(beto, Items.CAKE), 5, "pasteles");
        });
        prueba.runAfterDelay(50, () -> {
            prueba.assertValueEqual(ana.tienda.ofertas().get(1).quedan(), 0, "Ana no se enteró de que se acabaron");
            escenario.nivel.setDayTime(escenario.nivel.getDayTime() + 24_000);
        });
        prueba.runAfterDelay(80, () -> {
            prueba.assertValueEqual(ana.tienda.ofertas().get(1).quedan(), 2, "surtido del día siguiente");
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "tope")
    public static void nadieLeSacaALaTiendaMasQueSuTope(GameTestHelper prueba) {
        var escenario = conTienda(prueba, """
                tienda: puesto
                dialogo:
                  hola:
                    texto: Hola.
                    opciones:
                      - {texto: Tienda, hacer: [{abrir: tienda}], cerrar: sí}
                      - {texto: Trabajo, hacer: [{pagar: 20}], ir_a: hola}
                      - {texto: Premio, hacer: [{pagar: 500, sin_tope: sí}], ir_a: hola}
                """);
        var ana = cliente(escenario, 0);
        ana.getInventory().add(new ItemStack(Items.WHEAT, 64));
        ana.getInventory().add(new ItemStack(Items.WHEAT, 64));
        prueba.runAfterDelay(20, () -> {
            ana.hablarCon(escenario.cuerpo("nora"));
            ana.elegir(0);
            prueba.assertTrue(ana.ventana == null && ana.tienda != null, "«abrir: tienda» no la abrió");
            prueba.assertTrue(!RebaliaMod.charlas().estaHablando(ana), "La charla siguió abierta detrás de la tienda");
            prueba.assertValueEqual(ana.tienda.ofertas().get(3).puede(), 3, "cuántas veces puede vender");
            prueba.assertTrue(ana.tratar(TRIGO, 4).startsWith("Hoy ya no"), "Pasó del tope");
            ana.tratar(TRIGO, 3);
            prueba.assertTrue(ana.tratar(TRIGO, 1).startsWith("Hoy ya no"), "Pasó del tope de a poco");
            prueba.assertValueEqual(Caja.tiene(ana), 90L, "lo que ganó");
            // Hablando, cuenta para el mismo tope. Un premio sin tope, no.
            ana.hablarCon(escenario.cuerpo("nora"));
            prueba.assertTrue(ana.ventana.opciones().get(1).motivo().isPresent(), "Ofreció pagar más que el tope");
            ana.elegir(1);
            prueba.assertValueEqual(Caja.tiene(ana), 90L, "le pagó de más");
            ana.elegir(2);
            prueba.assertValueEqual(Caja.tiene(ana), 590L, "premio");
            // Al morir no se olvida lo que ya ganó hoy.
            var alMorir = new ServerPlayer(ana.server, ana.serverLevel(), ana.getGameProfile(), ana.clientInformation());
            alMorir.restoreFrom(ana, false);
            prueba.assertValueEqual(alMorir.getData(Registros.CUENTA).topes().total(), 90L, "tope al morir");
            var hoy = Caja.hoy;
            Caja.hoy = () -> hoy.getAsLong() + 1;
            ana.elegir(1);
            prueba.assertValueEqual(Caja.tiene(ana), 610L, "al otro día vuelve a pagar");
            Caja.hoy = hoy;
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "trampas")
    public static void lasTrampasNoSirven(GameTestHelper prueba) {
        var escenario = conTienda(prueba, "tienda: puesto\n");
        var ana = cliente(escenario, 1000);
        var gastado = new ItemStack(Items.IRON_PICKAXE);
        gastado.setDamageValue(200);
        ana.getInventory().add(gastado);
        var llena = new ItemStack(Items.SHULKER_BOX);
        llena.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND, 5))));
        ana.getInventory().add(llena);
        var conNombre = new ItemStack(Items.SHULKER_BOX);
        conNombre.set(DataComponents.CUSTOM_NAME, Component.literal("Mi caja"));
        prueba.runAfterDelay(20, () -> {
            prueba.assertTrue(ana.tienda == null, "La tienda se abrió sola");
            ana.tienda = null;
            ana.tratar(PAN, 1, 3);
            prueba.assertValueEqual(saldo(ana), 1000L, "Compró sin abrir la tienda");

            ana.hablarCon(escenario.cuerpo("nora"));
            for (int veces : new int[] {0, -1, -1000, Integer.MIN_VALUE, Integer.MAX_VALUE, 100_000}) {
                ana.tratar(PAN, veces, 3);
                ana.tratar(TRIGO, veces, 30);
            }
            ana.tratar(PAN, 1, 1);
            ana.tratar(PAN, 1, -3);
            ana.tratar("vende 1 minecraft:diamond", 1, 1);
            ana.tratar("vende 1 minecraft:compass", 1, 40);
            ana.tratar("vende 1 minecraft:clock", 1, 40);
            ana.tratar("vende 1 rebalia_mod:moneda_t4", 1, 1);
            prueba.assertValueEqual(ana.tratar(PICO, 1), "No llevas tantos", "compró un pico gastado");
            prueba.assertValueEqual(ana.tratar(CAJA, 1), "No llevas tantos", "compró una caja con cosas dentro");
            prueba.assertValueEqual(Caja.tiene(ana), 1000L, "Una trampa le cambió el dinero");
            ana.getInventory().add(conNombre);
            ana.tratar(CAJA, 1);
            prueba.assertValueEqual(Caja.tiene(ana), 1005L, "«cualquiera» debía aceptar una con nombre");
            prueba.assertValueEqual(cuantos(ana, Items.SHULKER_BOX), 1, "se llevó la caja llena");

            var lejos = escenario.en(20.5, 20.5);
            ana.llevar(lejos.x, lejos.y, lejos.z);
            prueba.assertTrue(ana.tratar(PAN, 1, 3) == null, "Compró de lejos");
            var cerca = escenario.en(11.5, 13.5);
            ana.llevar(cerca.x, cerca.y, cerca.z);
            ana.tratar(PAN, 1, 3);
            prueba.assertValueEqual(Caja.tiene(ana), 1005L, "Siguió comprando con la ventana cerrada");

            var maquina = FakePlayerFactory.getMinecraft(escenario.nivel);
            maquina.getData(Registros.CUENTA).poner(50);
            prueba.assertTrue(Caja.cobrar(maquina, 10, "x", "") != null, "Le cobró a una máquina");
            maquina.setData(Registros.CUENTA, new Cuenta());
            prueba.assertTrue(Caja.hacer(ana, new Caja.Movimiento("x", "x", "", 0), bolsa -> {
                bolsa.moverSaldo(1);
                return null;
            }) != null, "Aceptó un pago que no cuadra");
            prueba.assertValueEqual(Caja.tiene(ana), 1005L, "Un pago que no cuadra cambió algo");
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "cajero")
    public static void elCajeroCambiaYGuarda(GameTestHelper prueba) {
        var escenario = conTienda(prueba, "tienda: puesto\n");
        var ana = cliente(escenario, 0, 30, 5, 2, 1);
        escenario.poner(11, 0, 14, Registros.CAJERO.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
        prueba.runAfterDelay(20, () -> {
            ana.tocar(escenario.bloque(11, 0, 14));
        });
        prueba.runAfterDelay(22, () -> {
            prueba.assertValueEqual(ana.cajero.encima(), 1280L, "encima");
            ana.usarCajero(Orden.DEPOSITAR, 1280, "");
            prueba.assertValueEqual(monedas(ana), List.of(0, 0, 0, 0), "depositó todo");
            prueba.assertValueEqual(saldo(ana), 1280L, "cuenta");
            ana.usarCajero(Orden.DEPOSITAR, 1, "");
            ana.usarCajero(Orden.RETIRAR, 1281, "");
            ana.usarCajero(Orden.RETIRAR, 0, "");
            ana.usarCajero(Orden.RETIRAR, -500, "");
            ana.usarCajero(Orden.DEPOSITAR, -500, "");
            ana.usarCajero(Orden.RETIRAR, Long.MIN_VALUE, "");
            ana.usarCajero(Orden.PARTIR, Long.MAX_VALUE, "");
            ana.usarCajero(Orden.PARTIR, 0, "");
            ana.usarCajero(Orden.PARTIR, 2, "");
            prueba.assertValueEqual(saldo(ana), 1280L, "pidió lo que no podía");
            ana.usarCajero(Orden.RETIRAR, 1234, "");
            prueba.assertValueEqual(monedas(ana), List.of(4, 3, 2, 1), "retiro");
            ana.usarCajero(Orden.PARTIR, 3, "");
            prueba.assertValueEqual(monedas(ana), List.of(4, 3, 12, 0), "una de 1,000 en diez de 100");
            ana.usarCajero(Orden.JUNTAR, 0, "");
            prueba.assertValueEqual(monedas(ana), List.of(4, 3, 2, 1), "juntar");
            ana.usarCajero(Orden.DEPOSITAR, 500, "");
            prueba.assertValueEqual(saldo(ana), 546L, "deposita con cambio");
            prueba.assertValueEqual(Caja.tiene(ana), 1280L, "total");
            escenario.poner(11, 0, 14, Blocks.AIR.defaultBlockState());
            prueba.assertTrue(ana.usarCajero(Orden.RETIRAR, 1, "") == null, "Usó un cajero que ya no está");
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "mandar", timeoutTicks = 300)
    public static void mandarLeLlegaAunqueNoEste(GameTestHelper prueba) {
        var escenario = conTienda(prueba, "tienda: cajero\n");
        var ana = cliente(escenario, 1000);
        var beto = cliente(escenario, 0);
        JugadorFalso[] vuelve = new JugadorFalso[1];
        prueba.runAfterDelay(20, () -> {
            ana.hablarCon(escenario.cuerpo("nora"));
            prueba.assertTrue(ana.cajero.conocidos().contains("Falso1"), "No ofrece mandarle a Beto");
            ana.usarCajero(Orden.MANDAR, 100, "falso1");
            prueba.assertValueEqual(saldo(ana), 900L, "salió de la cuenta de Ana");
            prueba.assertValueEqual(saldo(beto), 100L, "llegó a la de Beto");
            prueba.assertTrue(beto.dijeron("Falso0 te mandó 100 monedas"), "No le avisaron: " + beto.mensajes);
            prueba.assertTrue(ana.usarCajero(Orden.MANDAR, 100, "Falso1").startsWith("Espera"), "Mandó dos en el mismo momento");
        });
        prueba.runAfterDelay(50, () -> {
            ana.usarCajero(Orden.MANDAR, 100, "Falso0");
            ana.usarCajero(Orden.MANDAR, 100, "Nadie");
            ana.usarCajero(Orden.MANDAR, 901, "Falso1");
            ana.usarCajero(Orden.MANDAR, -5, "Falso1");
            prueba.assertValueEqual(saldo(ana), 900L, "mandó lo que no debía");
            beto.desconectar();
            ana.usarCajero(Orden.MANDAR, 50, "Falso1");
            prueba.assertValueEqual(saldo(ana), 850L, "manda a quien no está");
            escenario.comando(ana, "rebalia dinero dar Falso1 7");
            prueba.assertTrue(ana.dijeron("cuando entre"), "dar a quien no está: " + ana.mensajes);
        });
        prueba.runAfterDelay(60, () -> vuelve[0] = escenario.jugadorQueVuelve("Falso1", 11.5, 13.5));
        prueba.runAfterDelay(70, () -> {
            prueba.assertValueEqual(saldo(vuelve[0]), 157L, "lo recibe al entrar");
            prueba.assertValueEqual(RebaliaMod.mercado().buzon().pendientes().size(), 2, "espera a que se guarde su archivo");
            vuelve[0].desconectar();
            prueba.assertValueEqual(RebaliaMod.mercado().buzon().pendientes().size(), 0, "ya está a salvo");
            vuelve[0] = escenario.jugadorQueVuelve("Falso1", 11.5, 13.5);
            prueba.assertValueEqual(saldo(vuelve[0]), 157L, "no se cobra dos veces");
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "comando_dinero")
    public static void elComandoCorrigeLaCuenta(GameTestHelper prueba) {
        var escenario = conTienda(prueba, "tienda: puesto\n");
        var ana = cliente(escenario, 10, 5);
        escenario.comando(ana, "rebalia dinero dar Falso0 90");
        prueba.assertValueEqual(saldo(ana), 100L, "dar");
        escenario.comando(ana, "rebalia dinero quitar Falso0 200");
        prueba.assertValueEqual(saldo(ana), 100L, "quitar de más");
        escenario.comando(ana, "rebalia dinero quitar Falso0 1");
        prueba.assertValueEqual(saldo(ana), 99L, "quitar");
        escenario.comando(ana, "rebalia dinero poner Falso0 500");
        prueba.assertValueEqual(saldo(ana), 500L, "poner");
        escenario.comando(ana, "rebalia dinero ver Falso0");
        prueba.assertTrue(ana.dijeron("500 monedas en su cuenta y 5 encima"), ana.mensajes.toString());
        escenario.comando(ana, "rebalia dinero ver Nadie");
        prueba.assertTrue(ana.dijeron("ha entrado"), ana.mensajes.toString());
        prueba.succeed();
    }

    /** Miles de compras, ventas y cambios al azar, válidos o no: el dinero solo cambia por lo que se compró y se vendió. */
    @GameTest(template = PATIO, batch = "cuadra")
    public static void conMilesDeTratosAlAzarTodoCuadra(GameTestHelper prueba) {
        var escenario = conTienda(prueba, "tienda: puesto\n");
        escenario.escribir("tiendas/puesto.yml", """
                tope: 0
                vende:
                  - {objeto: minecraft:bread, precio: 3}
                  - {objeto: minecraft:iron_pickaxe, precio: 137}
                compra:
                  - {objeto: minecraft:bread, cantidad: 5, paga: 7}
                """);
        escenario.cargar();
        var ana = cliente(escenario, 5000, 64, 64, 20, 3);
        var beto = cliente(escenario, 0);
        prueba.runAfterDelay(20, () -> {
            var azar = new Random(5);
            beto.hablarCon(escenario.cuerpo("nora"));
            for (int i = 0; i < 4000; i++) {
                long antes = Caja.tiene(ana);
                int panes = cuantos(ana, Items.BREAD);
                int picos = cuantos(ana, Items.IRON_PICKAXE);
                if (azar.nextInt(4) > 0) {
                    ana.hablarCon(escenario.cuerpo("nora"));
                    String clave = ana.tienda.ofertas().get(azar.nextInt(3)).clave();
                    ana.tratar(clave, azar.nextInt(70) - 2);
                } else {
                    RebaliaMod.mercado().abrir(ana, escenario.poblacion().vecino("nora"), "cajero", false);
                    ana.usarCajero(Orden.values()[azar.nextInt(4)], azar.nextInt(azar.nextBoolean() ? 5 : 3000), "");
                }
                if (azar.nextInt(20) == 0) {
                    ana.getInventory().items.set(azar.nextInt(36), new ItemStack(Items.DIRT, 1 + azar.nextInt(64)));
                    continue;
                }
                long debe = (panes - cuantos(ana, Items.BREAD)) / 5 * 7L;
                int compro = cuantos(ana, Items.BREAD) - panes;
                long cambio = compro > 0 ? -3L * compro : debe;
                cambio -= 137L * (cuantos(ana, Items.IRON_PICKAXE) - picos);
                prueba.assertValueEqual(Caja.tiene(ana), antes + cambio, "el dinero en el trato " + i);
                if (Caja.tiene(ana) < 200) {
                    ana.getData(Registros.CUENTA).poner(5000);
                }
            }
            prueba.succeed();
        });
    }
}
