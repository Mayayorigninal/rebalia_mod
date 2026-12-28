package rebalia.pruebas;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;
import rebalia.mod.charla.RedDeFrases;
import rebalia.mod.dialogo.LectorDeCorrecciones;
import rebalia.mod.editor.MesaDeFrases;
import rebalia.mod.poblacion.Archivador;

/** Corregir desde el juego lo que un NPC acaba de decir. */
@GameTestHolder(RebaliaMod.ID)
@PrefixGameTestTemplate(false)
public final class PruebasDeFrases {
    private static final String PATIO = "patio";
    private static final int PACIENCIA = 20_000;

    private PruebasDeFrases() {
    }

    private static Escenario conNora(GameTestHelper prueba, List<String> editores) {
        Ajustes.EDITORES.set(editores);
        var escenario = new Escenario(prueba, "12:00");
        escenario.escribir("caminos/patio.yml", "puntos:\n  aqui: {en: @11.5,11.5, mira: 0}\n");
        escenario.escribir("npcs/nora.yml", "nombre: Nora\nagenda: [{hora: 6:00, hacer: esperar, en: aqui}]\n"
                + "dialogo: {a: {texto: \"Hola, {jugador}.\", opciones: [{texto: Adiós.}]}}\n");
        escenario.cargar();
        return escenario;
    }

    @GameTest(template = PATIO, batch = "corregir_frase", timeoutTicks = PACIENCIA)
    public static void seCorrigeSinReiniciarYQuedaGuardada(GameTestHelper prueba) {
        var escenario = conNora(prueba, List.of("Falso0"));
        var ana = escenario.jugador(11.5, 13.5);
        prueba.startSequence().thenIdle(20).thenExecute(() -> {
            ana.hablarCon(escenario.cuerpo("nora"));
            var puede = ana.ultimo(RedDeFrases.Corregibles.class);
            prueba.assertTrue(puede != null && puede.turno() == ana.ventana.turno(), "No le dicen qué puede corregir");
            var trozo = puede.trozos().getFirst();
            prueba.assertValueEqual(trozo.ahora(), "Hola, {jugador}.", "con sus huecos");
            ana.delEditor.clear();
            MesaDeFrases.corregir(ana, new RedDeFrases.Corregir(trozo.numero(), RedDeFrases.CAMBIAR, "Hola, {victima}."));
            ana.leer();
            prueba.assertTrue(ana.ultimo(RedDeFrases.Corregida.class).error().contains("{victima}"), "Aceptó un hueco que no se puede llenar");
            ana.delEditor.clear();
            MesaDeFrases.corregir(ana, new RedDeFrases.Corregir(trozo.numero(), RedDeFrases.CAMBIAR, "¿Qué hay, {jugador}?"));
        }).thenWaitUntil(() -> {
            ana.leer();
            prueba.assertTrue(ana.ultimo(RedDeFrases.Corregida.class) != null, "Todavía no contesta");
        }).thenExecute(() -> {
            var quedo = ana.ultimo(RedDeFrases.Corregida.class);
            prueba.assertValueEqual(quedo.error(), "", "error");
            prueba.assertValueEqual(quedo.entera().getString(), "¿Qué hay, Falso0?", "lo que se pone en la ventana");
            ana.hablarCon(escenario.cuerpo("nora"));
            prueba.assertValueEqual(ana.leDicen(), "¿Qué hay, Falso0?", "la próxima vez");
            // Volver a leer la carpeta es lo que pasa al reiniciar.
            escenario.cargar();
            ana.hablarCon(escenario.cuerpo("nora"));
            prueba.assertValueEqual(ana.leDicen(), "¿Qué hay, Falso0?", "después de reiniciar");
            int numero = ana.ultimo(RedDeFrases.Corregibles.class).trozos().getFirst().numero();
            ana.server.getCommands().performPrefixedCommand(ana.createCommandSourceStack(), "rebalia frase volver " + numero);
        }).thenWaitUntil(() -> prueba.assertTrue(ana.dijeron("Desde ahora dirá: Hola, {jugador}."), "Todavía no vuelve")).thenExecute(() -> {
            ana.hablarCon(escenario.cuerpo("nora"));
            prueba.assertValueEqual(ana.leDicen(), "Hola, Falso0.", "al volver a la de antes");
            ana.server.getCommands().performPrefixedCommand(ana.createCommandSourceStack(), "rebalia frase");
            String clic = ana.clics.stream().filter(uno -> uno.contains("no_me_gusta")).reduce((uno, otro) -> otro).orElseThrow();
            ana.server.getCommands().performPrefixedCommand(ana.createCommandSourceStack(), clic);
        }).thenWaitUntil(() -> prueba.assertTrue(enDisco().contains("antes: \"Hola, {jugador}.\", no_me_gusta: sí, quien: Falso0"), enDisco()))
                .thenSucceed();
    }

    @GameTest(template = PATIO, batch = "corregir_sin_permiso", timeoutTicks = PACIENCIA)
    public static void sinPermisoNoSePuede(GameTestHelper prueba) {
        var escenario = conNora(prueba, List.of());
        var ana = escenario.jugador(11.5, 13.5);
        prueba.runAfterDelay(20, () -> {
            ana.hablarCon(escenario.cuerpo("nora"));
            prueba.assertTrue(ana.ultimo(RedDeFrases.Corregibles.class) == null, "Le llegó lo que no puede corregir");
            for (int numero = 1; numero < 50; numero++) {
                MesaDeFrases.corregir(ana, new RedDeFrases.Corregir(numero, RedDeFrases.CAMBIAR, "Ja"));
            }
            prueba.runAfterDelay(20, () -> {
                prueba.assertValueEqual(enDisco(), "", "correcciones");
                prueba.succeed();
            });
        });
    }

    private static String enDisco() {
        try {
            var ruta = Archivador.carpeta().resolve(LectorDeCorrecciones.ARCHIVO);
            return Files.exists(ruta) ? Files.readString(ruta) : "";
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }
}
