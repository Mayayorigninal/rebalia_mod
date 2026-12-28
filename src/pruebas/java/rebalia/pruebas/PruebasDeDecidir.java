package rebalia.pruebas;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rebalia.mod.RebaliaMod;
import rebalia.mod.datos.Actividad;
import rebalia.mod.entidad.Animo;
import rebalia.mod.mente.Cambio;
import rebalia.mod.mente.Proposito;
import rebalia.mod.mente.Reaccion;
import rebalia.mod.poblacion.Poblacion;

import static rebalia.pruebas.PruebasDeCombate.deNoche;
import static rebalia.pruebas.PruebasDeCombate.soltar;
import static rebalia.pruebas.PruebasDeCombate.vecino;

/** Lo que hace quien tiene mente ante un peligro. El archivo de cada prueba deja casi una sola salida, para que no dependa de la suerte. */
@GameTestHolder(RebaliaMod.ID)
@PrefixGameTestTemplate(false)
public final class PruebasDeDecidir {
    private static final String PATIO = "patio";
    private static final String MENTE = "tipo: aldeano\n";

    private PruebasDeDecidir() {
    }

    private static Reaccion decidio(Escenario escenario, String id) {
        var suya = RebaliaMod.vigilancia().ultimaDecision(escenario.cuerpo(id).vecino());
        return suya == null ? null : suya.hace();
    }

    @GameTest(template = PATIO, batch = "ayuda", timeoutTicks = 1200)
    public static void correPorElGuardiaYElGuardiaVa(GameTestHelper prueba) {
        var escenario = deNoche(prueba);
        escenario.escribir("mente/peligros.yml", """
                ve_un_monstruo:
                  vecino: {pedir_ayuda: 1000, refugiarse: 0.001}
                """);
        vecino(escenario, "marta", "Marta", "uno", MENTE);
        // Desde su puesto no llega hasta donde está el zombi.
        vecino(escenario, "bruno", "Bruno", "dos", "combate: {arma: minecraft:iron_sword, ataca: [monstruos], cuida: 4}\n");
        escenario.cargar();
        escenario.jugador(6.5, 4.5);
        boolean[] aviso = new boolean[1];
        prueba.onEachTick(() -> aviso[0] |= escenario.cuerpo("marta") != null && escenario.cuerpo("marta").animo() == Animo.AVISA);
        prueba.runAfterDelay(40, () -> {
            soltar(escenario, EntityType.ZOMBIE, 8.5, 15.5).setNoAi(true);
            prueba.succeedWhen(() -> {
                prueba.assertTrue(aviso[0], "Marta no fue por ayuda: " + decidio(escenario, "marta"));
                prueba.assertEntityNotPresent(EntityType.ZOMBIE);
                prueba.assertTrue(escenario.estaEn("bruno", 14.5, 6.5) && escenario.cuerpo("bruno").animo() == Animo.TRANQUILO, "Bruno no volvió");
            });
        });
    }

    @GameTest(template = PATIO, batch = "refugio", timeoutTicks = 900)
    public static void correASuCasaYLuegoVuelve(GameTestHelper prueba) {
        var escenario = deNoche(prueba);
        escenario.escribir("mente/peligros.yml", """
                ve_un_monstruo:
                  vecino: {refugiarse: 1000, pedir_ayuda: 0.001}
                """);
        escenario.escribir("npcs/marta.yml", """
                nombre: Marta
                tipo: aldeano
                agenda: [{hora: 6:00, hacer: esperar, en: uno}, {hora: 2:00, hacer: dormir, en: lejos}]
                """);
        escenario.cargar();
        escenario.jugador(6.5, 4.5);
        Mob[] zombi = new Mob[1];
        boolean[] llego = new boolean[1];
        prueba.onEachTick(() -> {
            if (!llego[0] && zombi[0] != null && escenario.cuerpo("marta").position().distanceTo(escenario.en(11.5, 3.5)) < 1.6) {
                llego[0] = true;
                zombi[0].discard();
            }
        });
        prueba.runAfterDelay(40, () -> {
            zombi[0] = soltar(escenario, EntityType.ZOMBIE, 8.5, 15.5);
            zombi[0].setNoAi(true);
            prueba.succeedWhen(() -> {
                prueba.assertTrue(llego[0], "Marta no llegó a su casa: " + decidio(escenario, "marta"));
                prueba.assertTrue(escenario.estaEn("marta", 8.5, 6.5) && escenario.cuerpo("marta").animo() == Animo.TRANQUILO, "No volvió");
            });
        });
    }

    @GameTest(template = PATIO, batch = "visita", timeoutTicks = 1200)
    public static void vaAVerAAlguienYRegresa(GameTestHelper prueba) {
        var escenario = deNoche(prueba);
        vecino(escenario, "marta", "Marta", "uno", MENTE);
        vecino(escenario, "bruno", "Bruno", "dos", MENTE);
        escenario.cargar();
        escenario.jugador(6.5, 2.5);
        prueba.runAfterDelay(40, () -> {
            var marta = escenario.cuerpo("marta");
            long hora = Poblacion.hora(escenario.nivel);
            RebaliaMod.poblacion().sentidos().mandar(marta.vecino(), new Cambio(hora + 20, hora + 400, "dos", Actividad.ESPERAR, "visitando a Bruno",
                    "bruno", false, Proposito.VISITA));
            prueba.runAfterDelay(300, () -> {
                double lejos = marta.distanceTo(escenario.cuerpo("bruno"));
                prueba.assertTrue(lejos > 1 && lejos < 2, "Está a " + lejos + " bloques de Bruno");
                prueba.succeedWhen(() -> prueba.assertTrue(escenario.estaEn("marta", 8.5, 6.5), "No regresó"));
            });
        });
    }

    @GameTest(template = PATIO, batch = "suplica", timeoutTicks = 400)
    public static void malheridaSuplicaYSuHermanaLaDefiende(GameTestHelper prueba) {
        var escenario = deNoche(prueba);
        escenario.escribir("mente/peligros.yml", """
                le_pegan:
                  vecino: {esconderse: 1000, huir: 0.001}
                malherido:
                  vecino: {suplicar: 1000, huir: 0.001}
                atacan_a_quien_quiere:
                  vecino: {pelear: 1000, huir: 0.001}
                """);
        vecino(escenario, "marta", "Marta", "uno", MENTE + "mortal: sí\nlazos: {nora: {es: hermana, aprecio: 80}}\n");
        vecino(escenario, "nora", "Nora", "dos", MENTE);
        escenario.cargar();
        var ana = escenario.jugador(9.5, 6.5);
        ana.setGameMode(GameType.SURVIVAL);
        prueba.runAfterDelay(40, () -> {
            for (int golpe = 0; golpe < 3; golpe++) {
                prueba.runAfterDelay(golpe * 15L + 1, () -> escenario.cuerpo("marta").hurt(escenario.nivel.damageSources().playerAttack(ana), 5));
            }
            prueba.runAfterDelay(34, () -> {
                prueba.assertValueEqual(escenario.cuerpo("marta").animo(), Animo.SUPLICA, "Marta");
                prueba.assertValueEqual(escenario.cuerpo("nora").animo(), Animo.PELEA, "Nora");
                prueba.succeed();
            });
        });
    }
}
