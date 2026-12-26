package rebalia.pruebas;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;
import rebalia.mod.apariencia.Dibujo;
import rebalia.mod.apariencia.Prenda;
import rebalia.mod.datos.Plantilla;
import rebalia.mod.editor.MesaDePlantillas;
import rebalia.mod.editor.MesaDePrendas;
import rebalia.mod.editor.RedDelEditor;
import rebalia.mod.entidad.RedDePrendas;
import rebalia.mod.poblacion.Archivador;

/** Subir ropa propia desde el juego y sacar muchos NPCs de uno. */
@GameTestHolder(RebaliaMod.ID)
@PrefixGameTestTemplate(false)
public final class PruebasDePrendas {
    private static final String PATIO = "patio";
    private static final int PACIENCIA = 20_000;

    private PruebasDePrendas() {
    }

    private static Escenario conNora(GameTestHelper prueba) {
        Ajustes.EDITORES.set(List.of("Falso0"));
        var escenario = new Escenario(prueba, "12:00");
        escenario.escribir("caminos/patio.yml", """
                puntos:
                  aqui: {en: @11.5,11.5, mira: 0, radio: 3}
                  casa_1_cama: @5.5,11.5
                  casa_2_cama: @5.5,13.5
                  casa_3_cama: @5.5,15.5
                caminos:
                  - [aqui, casa_1_cama]
                  - [aqui, casa_2_cama]
                  - [aqui, casa_3_cama]
                """);
        escenario.escribir("npcs/nora.yml", """
                nombre: Nora
                agenda:
                  - {hora: 6:00, hacer: esperar, en: aqui}
                  - {hora: 22:00, hacer: dormir, en: casa_1_cama}
                apariencia: {ropa: civil}
                """);
        escenario.cargar();
        return escenario;
    }

    private static <T> T llego(GameTestHelper prueba, JugadorFalso jugador, Class<T> clase) {
        T mensaje = jugador.ultimo(clase);
        prueba.assertTrue(mensaje != null, "Todavía no llega " + clase.getSimpleName() + ": " + jugador.delEditor);
        return mensaje;
    }

    private static byte[] png(int color) {
        int[] pixeles = new int[Prenda.LADO * Prenda.LADO];
        Arrays.fill(pixeles, color);
        return Dibujo.escribir(pixeles);
    }

    @GameTest(template = PATIO, batch = "prendas_subir", timeoutTicks = PACIENCIA)
    public static void loQueSeSubeSeLoPoneUnNpc(GameTestHelper prueba) {
        var escenario = conNora(prueba);
        var ana = escenario.jugador(11.5, 13.5);
        Path dibujo = Archivador.carpeta().resolve("prendas/capa_real.png");
        prueba.startSequence()
                .thenWaitUntil(() -> prueba.assertTrue(escenario.cuerpo("nora") != null, "Nora no aparece"))
                .thenExecute(() -> MesaDePrendas.subir(ana, new RedDelEditor.Subir("Capa real", 0, "todos", List.of("gala"), png(0xff884422))))
                .thenWaitUntil(() -> prueba.assertValueEqual(llego(prueba, ana, RedDelEditor.Subida.class).prenda(), "propia/capa_real", "prenda"))
                .thenExecute(() -> {
                    prueba.assertTrue(Files.exists(dibujo), "No se guardó el dibujo");
                    escenario.escribir("npcs/nora.yml", """
                            nombre: Nora
                            agenda: [{hora: 6:00, hacer: esperar, en: aqui}]
                            apariencia: {ropa: gala}
                            """);
                    escenario.cargar();
                })
                .thenWaitUntil(() -> prueba.assertTrue(escenario.cuerpo("nora").apariencia().ropa().startsWith("propia/capa_real/"),
                        "Nora no se la puso"))
                .thenExecute(() -> {
                    ana.pedirDibujo(escenario.cuerpo("nora").apariencia().ropa());
                    ana.pedirDibujo("propia/no_existe/0");
                })
                .thenWaitUntil(() -> prueba.assertValueEqual(ana.delEditor.stream().filter(RedDePrendas.Llega.class::isInstance).count(), 2L, "dibujos"))
                .thenExecute(() -> {
                    var llegaron = ana.delEditor.stream().filter(RedDePrendas.Llega.class::isInstance).map(RedDePrendas.Llega.class::cast).toList();
                    prueba.assertValueEqual(Dibujo.leer(llegaron.getFirst().png()).pixeles()[0], 0xff884422, "color");
                    prueba.assertValueEqual(llegaron.getLast().png().length, 0, "dibujo que no existe");
                    ana.delEditor.clear();
                    MesaDePrendas.subir(ana, new RedDelEditor.Subir("Mala", 0, "todos", List.of(), new byte[500]));
                })
                .thenWaitUntil(() -> prueba.assertTrue(llego(prueba, ana, RedDelEditor.Noticia.class).texto().contains("no es una imagen PNG"),
                        "La aceptó"))
                .thenExecute(() -> {
                    var intruso = escenario.jugador(11.5, 14.5);
                    MesaDePrendas.subir(intruso, new RedDelEditor.Subir("Intrusa", 0, "todos", List.of(), png(-1)));
                    MesaDePlantillas.sacar(intruso, new RedDelEditor.SacarVarios("npcs/nora.yml", 5, 0, false));
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    prueba.assertTrue(!Files.exists(dibujo.resolveSibling("intrusa.png")), "Subió sin permiso");
                    prueba.assertValueEqual(escenario.poblacion().datos().fichas().size(), 1, "NPCs");
                })
                .thenSucceed();
    }

    @GameTest(template = PATIO, batch = "prendas_varios", timeoutTicks = PACIENCIA)
    public static void salenVariosYSePuedenBorrar(GameTestHelper prueba) {
        var escenario = conNora(prueba);
        var ana = escenario.jugador(11.5, 13.5);
        prueba.startSequence()
                .thenExecute(() -> MesaDePlantillas.sacar(ana, new RedDelEditor.SacarVarios("npcs/nora.yml", 3, Plantilla.Ropa.IGUAL.ordinal(), true)))
                .thenWaitUntil(() -> llego(prueba, ana, RedDelEditor.Sacados.class))
                .thenExecute(() -> {
                    prueba.assertValueEqual(ana.ultimo(RedDelEditor.Sacados.class).sinCama(), 1, "sin cama");
                    var camas = escenario.poblacion().datos().fichas().values().stream()
                            .map(ficha -> ficha.jornada().pasos().getLast().puntos().getFirst()).sorted().toList();
                    prueba.assertValueEqual(camas, Stream.concat(Stream.of("casa_1_cama"),
                            IntStream.rangeClosed(1, 3).mapToObj(casa -> "casa_" + casa + "_cama")).toList(), "camas");
                })
                .thenWaitUntil(() -> prueba.assertTrue(escenario.poblacion().datos().fichas().keySet().stream()
                        .allMatch(id -> escenario.cuerpo(id) != null), "Aún no aparecen todos"))
                .thenExecute(() -> {
                    ana.delEditor.clear();
                    MesaDePlantillas.sacar(ana, new RedDelEditor.SacarVarios("", 0, 0, false));
                })
                .thenWaitUntil(() -> prueba.assertTrue(!llego(prueba, ana, RedDelEditor.Noticia.class).esError(), "No los borró"))
                .thenExecute(() -> prueba.assertValueEqual(escenario.poblacion().datos().fichas().keySet().toString(), "[nora]", "quedan"))
                .thenSucceed();
    }
}
