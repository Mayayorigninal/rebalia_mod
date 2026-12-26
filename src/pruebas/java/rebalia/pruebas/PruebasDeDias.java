package rebalia.pruebas;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rebalia.mod.RebaliaMod;
import rebalia.mod.datos.Dia;
import rebalia.mod.datos.Faena;
import rebalia.mod.entidad.NpcEntity;
import rebalia.mod.poblacion.Archivador;

/** Lo que cambia la vida de todos: la lluvia y los días especiales. */
@GameTestHolder(RebaliaMod.ID)
@PrefixGameTestTemplate(false)
public final class PruebasDeDias {
    private static final String PATIO = "patio";

    private PruebasDeDias() {
    }

    private static Escenario conPlaza(GameTestHelper prueba, String agenda) {
        var escenario = new Escenario(prueba, "10:00");
        escenario.escribir("caminos/patio.yml", """
                puntos:
                  norte: {en: @4.5,4.5, se_llama: el muelle}
                  sur: {en: @4.5,20.5, se_llama: la plaza}
                  portal: {en: @18.5,12.5, techo: sí}
                  cruce: @4.5,12.5
                caminos:
                  - [norte, cruce, sur]
                  - [cruce, portal]
                """);
        escenario.escribir("npcs/nora.yml", "nombre: Nora\ntitulo: Sastre\nvelocidad: 0.13\nagenda:\n" + agenda.indent(2));
        return escenario;
    }

    @GameTest(template = PATIO, batch = "busca_techo", timeoutTicks = 1600)
    public static void quienPaseaBuscaTecho(GameTestHelper prueba) {
        var escenario = conPlaza(prueba, """
                variacion: 0
                horas:
                  - {hora: 6:00, hacer: pasear, en: [norte, sur], pausa: 1-2}
                  - {hora: 22:00, hacer: esperar, en: portal}
                """);
        escenario.cargar();
        escenario.jugador(12.5, 5.5);
        prueba.startSequence()
                .thenExecuteAfter(60, () -> escenario.llover(true))
                .thenWaitUntil(() -> prueba.assertTrue(escenario.estaEn("nora", 18.5, 12.5), "No se fue a lo techado"))
                .thenExecuteAfter(40, () -> {
                    prueba.assertTrue(escenario.estaEn("nora", 18.5, 12.5), "No se quedó bajo techo");
                    prueba.assertValueEqual(leido(escenario), "Sastre, espera a que deje de llover", "lo que se lee");
                    escenario.llover(false);
                })
                .thenWaitUntil(() -> prueba.assertTrue(escenario.estaEn("nora", 4.5, 4.5) || escenario.estaEn("nora", 4.5, 20.5),
                        "Escampó y no volvió a pasear"))
                .thenSucceed();
    }

    private static String leido(Escenario escenario) {
        return escenario.cuerpo("nora").queHace();
    }

    @GameTest(template = PATIO, batch = "fiesta", timeoutTicks = 600)
    public static void unDiaAnunciadoCambiaLoQueHacen(GameTestHelper prueba) {
        var escenario = conPlaza(prueba, """
                horas:
                  - {hora: 6:00, hacer: trabajar, en: portal, faena: barrer}
                otros_dias:
                  fiesta: [{hora: 6:00, hacer: esperar, en: cruce, se_lee: de fiesta}]
                """);
        escenario.escribir("dias/fiesta.yml", "# La del pueblo\nnombre: Fiesta\n");
        escenario.cargar();
        var ana = escenario.jugador(12.5, 5.5);
        long hoy = Dia.numero(escenario.nivel.getDayTime());
        prueba.startSequence()
                .thenExecuteAfter(30, () -> {
                    NpcEntity nora = escenario.cuerpo("nora");
                    prueba.assertTrue(nora.faena() == Faena.BARRER && !nora.getMainHandItem().isEmpty(), "No está barriendo con su escoba");
                    prueba.assertValueEqual(leido(escenario), "Sastre, barriendo", "lo que se lee");
                    escenario.comando(ana, "rebalia dia anunciar fiesta");
                    prueba.assertTrue(ana.dijeron("será hoy"), "Respondió: " + ana.mensajes);
                    prueba.assertTrue(escenario.estaEn("nora", 18.5, 12.5), "Apareció en la fiesta en vez de ir caminando");
                })
                .thenWaitUntil(() -> prueba.assertTrue(escenario.estaEn("nora", 4.5, 12.5), "No fue a la fiesta"))
                .thenExecuteAfter(20, () -> {
                    prueba.assertValueEqual(leido(escenario), "Sastre, de fiesta", "lo que se lee");
                    prueba.assertValueEqual(leer("dias/fiesta.yml"), "# La del pueblo\nnombre: Fiesta\nfechas: [" + hoy + "]\n", "el archivo");
                    escenario.comando(ana, "rebalia dia cancelar fiesta");
                    prueba.assertValueEqual(leer("dias/fiesta.yml"), "# La del pueblo\nnombre: Fiesta\n", "el archivo");
                })
                .thenWaitUntil(() -> prueba.assertTrue(escenario.estaEn("nora", 18.5, 12.5), "No volvió a trabajar"))
                .thenSucceed();
    }

    private static String leer(String archivo) {
        try {
            return Files.readString(Archivador.carpeta().resolve(archivo));
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    /** Al marcar un lugar se anota solo si tiene techo. */
    @GameTest(template = PATIO, batch = "techo", timeoutTicks = 100, skyAccess = true)
    public static void elTechoSeAnotaSolo(GameTestHelper prueba) {
        var escenario = new Escenario(prueba, "10:00");
        var ana = escenario.jugador(5.5, 5.5);
        for (int x = 4; x <= 7; x++) {
            for (int z = 4; z <= 7; z++) {
                escenario.poner(x, 4, z, Blocks.OAK_PLANKS.defaultBlockState());
            }
        }
        escenario.comando(ana, "rebalia camino editar patio");
        escenario.comando(ana, "rebalia camino punto portal");
        var claro = escenario.en(15.5, 15.5);
        ana.llevar(claro.x, claro.y, claro.z);
        escenario.comando(ana, "rebalia camino punto patio");
        var caminos = escenario.poblacion().datos().caminos();
        prueba.assertTrue(caminos.punto("portal").techo(), "No vio el techo: " + ana.mensajes);
        prueba.assertTrue(!caminos.punto("patio").techo(), "Vio un techo donde no hay");
        for (int x = 4; x <= 7; x++) {
            for (int z = 4; z <= 7; z++) {
                escenario.poner(x, 4, z, Blocks.AIR.defaultBlockState());
            }
        }
        escenario.comando(ana, "rebalia camino techos");
        prueba.assertTrue(!escenario.poblacion().datos().caminos().punto("portal").techo(), "Sigue con techo: " + ana.mensajes);
        prueba.succeed();
    }
}
