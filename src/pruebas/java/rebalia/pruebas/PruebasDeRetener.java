package rebalia.pruebas;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;
import rebalia.mod.charla.Red;
import rebalia.mod.entidad.Animo;
import rebalia.mod.entidad.NpcEntity;

/** Qué pasa con el día de un NPC si alguien lo entretiene mucho rato. */
@GameTestHolder(RebaliaMod.ID)
@PrefixGameTestTemplate(false)
public final class PruebasDeRetener {
    private static final String PATIO = "patio";
    private static final int PACIENCIA_DE_SIEMPRE = 120;

    private PruebasDeRetener() {
    }

    /** Nora va al este a las 7:00, al norte a las 7:30 y a dormir al sur a las 8:00. */
    private static Escenario conDiaOcupado(GameTestHelper prueba, int espera) {
        Ajustes.ESPERA_DE_RESPUESTA.set(espera);
        var escenario = new Escenario(prueba, "6:58");
        escenario.escribir("caminos/patio.yml", """
                puntos:
                  oeste: @2.5,11.5
                  centro: @11.5,11.5
                  este: @20.5,11.5
                  norte: @11.5,3.5
                  sur: @11.5,19.5
                caminos:
                  - [oeste, centro, este]
                  - [norte, centro, sur]
                """);
        escenario.escribir("npcs/nora.yml", """
                nombre: Nora
                tipo: aldeano
                velocidad: 0.13
                agenda:
                  variacion: 0
                  horas:
                    - {hora: 6:00, hacer: esperar, en: oeste}
                    - {hora: 7:00, hacer: esperar, en: este}
                    - {hora: 7:30, hacer: esperar, en: norte}
                    - {hora: 8:00, hacer: dormir, en: sur}
                dialogo: {a: {texto: Hola., opciones: [{texto: Adiós.}]}}
                """);
        escenario.cargar();
        escenario.poblacion().mentes().olvidarTodo(escenario.poblacion());
        return escenario;
    }

    private static void detener(Escenario escenario, JugadorFalso ana) {
        NpcEntity nora = escenario.cuerpo("nora");
        ana.llevar(nora.getX(), nora.getY(), nora.getZ() + 3);
        ana.hablarCon(nora);
        escenario.prueba.assertTrue(ana.ventana != null, "No le contestó");
    }

    /** Se le pasa la hora de dos cosas. Al soltarla va directo a la que toca, sin pasar por la que perdió. */
    @GameTest(template = PATIO, batch = "retenida", timeoutTicks = 2000)
    public static void alSoltarlaVaALoQueTocaAEsaHora(GameTestHelper prueba) {
        var escenario = conDiaOcupado(prueba, PACIENCIA_DE_SIEMPRE * 10);
        var ana = escenario.jugador(11.5, 14.5);
        double[] aqui = new double[1];
        escenario.a("7:03", () -> {
            detener(escenario, ana);
            aqui[0] = escenario.cuerpo("nora").getX();
        });
        escenario.a("7:40", () -> {
            prueba.assertTrue(ana.ventana != null && Math.abs(escenario.cuerpo("nora").getX() - aqui[0]) < 0.3, "No se quedó con quien le habla");
            ana.contestar(Red.CERRAR);
        });
        boolean[] fueAlEste = new boolean[1];
        prueba.onEachTick(() -> fueAlEste[0] |= escenario.estaEn("nora", 20.5, 11.5));
        escenario.a("7:58", () -> {
            prueba.assertTrue(escenario.estaEn("nora", 11.5, 3.5), "No fue a lo que le tocaba: está en " + escenario.cuerpo("nora").position().subtract(escenario.en(0, 0)));
            prueba.assertFalse(fueAlEste[0], "Fue a lo que ya se le había pasado");
            prueba.succeed();
        });
    }

    /** Llega la hora de dormir a media charla y quien le hablaba se desconecta. */
    @GameTest(template = PATIO, batch = "retenida_de_noche", timeoutTicks = 2500)
    public static void siQuienLeHablaSeDesconectaSeVaADormir(GameTestHelper prueba) {
        var escenario = conDiaOcupado(prueba, PACIENCIA_DE_SIEMPRE * 10);
        // Alguien más, para que siga teniendo cuerpo.
        escenario.jugador(4.5, 18.5);
        var ana = escenario.jugador(11.5, 14.5);
        escenario.a("7:03", () -> detener(escenario, ana));
        escenario.a("8:05", () -> {
            prueba.assertFalse(escenario.cuerpo("nora").isSleeping(), "Se durmió mientras le hablaban");
            ana.desconectar();
        });
        escenario.a("8:35", () -> {
            prueba.assertTrue(escenario.estaEn("nora", 11.5, 19.5), "No se fue a dormir");
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "retenida_sin_contestar", timeoutTicks = 1500)
    public static void siNoLeContestanSeDespideYSigue(GameTestHelper prueba) {
        var escenario = conDiaOcupado(prueba, 10);
        var ana = escenario.jugador(11.5, 14.5);
        escenario.a("7:03", () -> {
            detener(escenario, ana);
            ana.oidos.clear();
        });
        // Diez segundos son doce minutos del juego.
        escenario.a("7:16", () -> {
            prueba.assertTrue(ana.ventana == null, "Sigue esperando");
            prueba.assertTrue(!ana.oidos.isEmpty(), "Se fue sin decir nada");
        });
        escenario.a("7:29", () -> {
            Ajustes.ESPERA_DE_RESPUESTA.set(PACIENCIA_DE_SIEMPRE);
            prueba.assertTrue(escenario.estaEn("nora", 20.5, 11.5), "No siguió su camino");
            prueba.succeed();
        });
    }

    /** Con la tienda abierta tampoco se le puede tener ahí todo el día. */
    @GameTest(template = PATIO, batch = "retenida_vendiendo", timeoutTicks = 1500)
    public static void siNoLeCompranCierraLaTienda(GameTestHelper prueba) {
        var escenario = conDiaOcupado(prueba, 10);
        escenario.escribir("tiendas/puesto.yml", "vende: [{objeto: minecraft:bread, precio: 3}]\n");
        escenario.cargar();
        var ana = escenario.jugador(11.5, 14.5);
        escenario.a("7:03", () -> {
            NpcEntity nora = escenario.cuerpo("nora");
            ana.llevar(nora.getX(), nora.getY(), nora.getZ() + 3);
            RebaliaMod.mercado().abrir(ana, escenario.poblacion().vecino("nora"), "puesto", false);
            ana.leer();
            prueba.assertTrue(ana.tienda != null, "No abrió su tienda");
        });
        escenario.a("7:16", () -> {
            Ajustes.ESPERA_DE_RESPUESTA.set(PACIENCIA_DE_SIEMPRE);
            prueba.assertTrue(ana.tienda == null, "Sigue atendiendo");
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "retenida_en_peligro", timeoutTicks = 900)
    public static void unPeligroCortaLaCharla(GameTestHelper prueba) {
        var escenario = conDiaOcupado(prueba, PACIENCIA_DE_SIEMPRE);
        prueba.killAllEntities();
        var ana = escenario.jugador(11.5, 14.5);
        escenario.a("7:03", () -> {
            detener(escenario, ana);
            NpcEntity nora = escenario.cuerpo("nora");
            var zombi = PruebasDeCombate.soltar(escenario, EntityType.ZOMBIE, 2.5, 11.5);
            zombi.setNoAi(true);
            zombi.setPos(nora.getX() - 3, nora.getY(), nora.getZ());
        });
        prueba.runAfterDelay(200, () -> prueba.succeedWhen(() -> {
            prueba.assertTrue(ana.ventana == null, "Siguen platicando con un zombi al lado");
            prueba.assertTrue(escenario.cuerpo("nora").animo() != Animo.TRANQUILO, "Está muy tranquila");
        }));
    }
}
