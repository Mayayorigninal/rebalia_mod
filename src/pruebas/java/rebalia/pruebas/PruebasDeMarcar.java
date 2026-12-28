package rebalia.pruebas;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rebalia.mod.RebaliaMod;
import rebalia.mod.datos.Hora;

/** «/rebalia camino»: marcar caminos caminando. */
@GameTestHolder(RebaliaMod.ID)
@PrefixGameTestTemplate(false)
public final class PruebasDeMarcar {
    private static final String PATIO = "patio";

    private PruebasDeMarcar() {
    }

    @GameTest(template = PATIO, batch = "marcar", timeoutTicks = 1500)
    public static void unCaminoSeMarcaCaminando(GameTestHelper prueba) {
        var escenario = new Escenario(prueba, "6:58");
        escenario.casa();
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

    /** Una pasada por la orilla basta para medir la calle, otra pasada no hace otra, y los vecinos la usan toda. */
    @GameTest(template = PATIO, batch = "ancho", timeoutTicks = 2500)
    public static void unaCalleAnchaEsUnaSola(GameTestHelper prueba) {
        var escenario = new Escenario(prueba, "6:58");
        for (int x = 2; x <= 22; x++) {
            for (int z = 12; z <= 18; z++) {
                escenario.poner(x, -1, z, Blocks.COBBLESTONE.defaultBlockState());
            }
        }
        JugadorFalso jugador = escenario.jugador(5, 12.6);
        escenario.comando(jugador, "rebalia camino editar patio");
        escenario.comando(jugador, "rebalia camino grabar");
        int ida = andar(escenario, jugador, new double[][] {{5, 12.6}, {20, 12.6}});
        prueba.runAfterDelay(ida + 2, () -> {
            escenario.comando(jugador, "rebalia camino terminar");
            prueba.assertTrue(jugador.dijeron("7 bloques de ancho"), "Respondió: " + jugador.mensajes);
            jugador.llevar(escenario.en(20, 17.5).x, escenario.en(20, 17.5).y, escenario.en(20, 17.5).z);
            escenario.comando(jugador, "rebalia camino grabar");
            int vuelta = andar(escenario, jugador, new double[][] {{20, 17.5}, {5, 17.5}});
            prueba.runAfterDelay(vuelta + 2, () -> {
                escenario.comando(jugador, "rebalia camino terminar");
                prueba.assertTrue(jugador.dijeron("otro carril"), "Respondió: " + jugador.mensajes);
                var caminos = escenario.poblacion().datos().caminos();
                prueba.assertTrue(caminos.tramos().size() == caminos.puntos().size() - 1 && caminos.puntos().size() == 2,
                        "Quedaron " + caminos.tramos().size() + " tramos: " + caminos.puntos());
                prueba.assertTrue(caminos.tramos().stream().allMatch(tramo -> caminos.ancho(tramo[0].nombre(), tramo[1].nombre()) == 7),
                        "Ya no mide 7: " + caminos.puntos() + caminos.tramos().stream()
                                .map(tramo -> caminos.ancho(tramo[0].nombre(), tramo[1].nombre())).toList());
                for (var punto : caminos.puntos()) {
                    prueba.assertTrue(Math.abs(punto.z() - escenario.en(0, 15.5).z) < 0.6, punto.nombre() + " no está al centro");
                }
                prueba.succeed();
            });
        });
    }

    /** Si algo estorba lo dice, esté a medio camino o encima de un punto, y en los dos sentidos. */
    @GameTest(template = PATIO, batch = "avisar", timeoutTicks = 100)
    public static void avisaSiAlgoEstorba(GameTestHelper prueba) {
        var escenario = Escenario.conCaminante(prueba);
        JugadorFalso jugador = escenario.jugador(11, 6);
        escenario.comando(jugador, "rebalia camino editar patio");
        revisarAviso(escenario, jugador, false, "sin estorbos");
        columna(escenario, 20, 2, Blocks.STONE);
        revisarAviso(escenario, jugador, true, "con una columna sobre el último punto");
        columna(escenario, 20, 2, Blocks.AIR);
        columna(escenario, 11, 2, Blocks.STONE);
        revisarAviso(escenario, jugador, true, "con una columna a medio camino");
        columna(escenario, 11, 2, Blocks.AIR);
        columna(escenario, 11, 1, Blocks.STONE);
        revisarAviso(escenario, jugador, false, "con un solo bloque, que se puede subir");
        prueba.succeed();
    }

    private static void columna(Escenario escenario, int x, int alto, Block bloque) {
        for (int y = 0; y < alto; y++) {
            escenario.poner(x, y, 11, bloque.defaultBlockState());
        }
    }

    private static void revisarAviso(Escenario escenario, JugadorFalso jugador, boolean avisa, String caso) {
        for (String puntos : List.of("oeste este", "este oeste")) {
            escenario.comando(jugador, "rebalia camino unir " + puntos);
            escenario.prueba.assertTrue(jugador.dijeron("Unidos"), "No unió: " + jugador.mensajes);
            escenario.prueba.assertTrue(jugador.dijeron("no se puede ir y volver") == avisa,
                    "«" + puntos + "» " + caso + ": " + jugador.mensajes);
        }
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
}
