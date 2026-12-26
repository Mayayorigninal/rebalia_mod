package rebalia.pruebas;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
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
