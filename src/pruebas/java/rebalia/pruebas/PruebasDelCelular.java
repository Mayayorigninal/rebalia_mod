package rebalia.pruebas;

import java.util.List;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;
import rebalia.mod.celular.Celular;
import rebalia.mod.celular.RedDelCelular;
import rebalia.mod.celular.RedDelCelular.Aplicacion;
import rebalia.mod.celular.RedDelCelular.Paso;

/** El celular, del lado del servidor: lo que contesta a cada cosa que se le pide. */
@GameTestHolder(RebaliaMod.ID)
@PrefixGameTestTemplate(false)
public final class PruebasDelCelular {
    private static final String PATIO = "patio";

    private PruebasDelCelular() {
    }

    private static Escenario conCasa(GameTestHelper prueba) {
        var escenario = new Escenario(prueba, "12:00");
        escenario.casa();
        for (int x = 2; x <= 8; x++) {
            for (int z = 2; z <= 8; z++) {
                escenario.poner(x, 3, z, Blocks.OAK_PLANKS.defaultBlockState());
            }
        }
        escenario.escribir("caminos/patio.yml", """
                puntos:
                  esquina: @5.5,12.5
                  fuente: {en: @20.5,12.5, se_llama: la fuente}
                caminos:
                  - [esquina, fuente]
                """);
        escenario.escribir("npcs/nora.yml", """
                nombre: Nora
                agenda:
                  variacion: 0
                  horas:
                    - {hora: 6:00, hacer: esperar, en: fuente}
                    - {hora: 22:00, hacer: dormir, en: cama}
                lugares: {cama: esquina}
                """);
        escenario.cargar();
        return escenario;
    }

    private static <T> T llego(GameTestHelper prueba, JugadorFalso jugador, Class<T> clase) {
        T mensaje = jugador.ultimo(clase);
        prueba.assertTrue(mensaje != null, "No llegó " + clase.getSimpleName() + ": " + jugador.delEditor);
        return mensaje;
    }

    private static RedDelCelular.Visto fotoALaPuerta(GameTestHelper prueba, Escenario escenario, JugadorFalso jugador) {
        jugador.delEditor.clear();
        jugador.lookAt(EntityAnchorArgument.Anchor.EYES, escenario.bloque(5, 1, 8).getCenter());
        Celular.foto(jugador);
        return llego(prueba, jugador, RedDelCelular.Visto.class);
    }

    private static void elegir(GameTestHelper prueba, JugadorFalso jugador, RedDelCelular.Visto foto, String etiqueta, String dato) {
        var opcion = foto.opciones().stream().filter(una -> una.etiqueta().startsWith(etiqueta)).findFirst().orElse(null);
        prueba.assertTrue(opcion != null, "No ofrece «" + etiqueta + "»: " + foto);
        jugador.delEditor.clear();
        Celular.elegir(jugador, foto.foto(), opcion.numero(), dato);
    }

    /** Una foto a la puerta guarda la casa, otra le da su cama a Nora, y las dos salen en el mapa y en la lista. */
    @GameTest(template = PATIO, batch = "celular", timeoutTicks = 400)
    public static void unaFotoGuardaLaCasa(GameTestHelper prueba) {
        Ajustes.EDITORES.set(List.of("Falso0"));
        var escenario = conCasa(prueba);
        JugadorFalso jugador = escenario.jugador(5.5, 11.5);
        prueba.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    var foto = fotoALaPuerta(prueba, escenario, jugador);
                    prueba.assertTrue(foto.renglones().stream().anyMatch(uno -> uno.contains("1 cama")), "No vio la cama: " + foto);
                    elegir(prueba, jugador, foto, "Guardar esta casa", "la Casa Azul");
                })
                .thenWaitUntil(() -> prueba.assertTrue(escenario.poblacion().datos().casas().todas().containsKey("casa_azul"),
                        "No se guardó: " + jugador.delEditor))
                .thenExecute(() -> elegir(prueba, jugador, fotoALaPuerta(prueba, escenario, jugador), "Que viva aquí", "nora"))
                .thenWaitUntil(() -> prueba.assertValueEqual(escenario.poblacion().datos().casas().vivenEn("casa_azul"), List.of("nora"), "viven"))
                .thenExecute(() -> {
                    Celular.pedir(jugador, Aplicacion.CASAS.ordinal());
                    var casa = llego(prueba, jugador, RedDelCelular.Casas.class).todas().getFirst();
                    prueba.assertValueEqual(casa.viven(), List.of("Nora"), "nombres de quien vive");
                    Celular.pedir(jugador, Aplicacion.MAPA.ordinal());
                    var mapa = llego(prueba, jugador, RedDelCelular.Mapa.class);
                    prueba.assertTrue(mapa.calles().size() == 1 && mapa.casas().size() == 1 && mapa.vecinos().size() == 1, "Mapa: " + mapa);
                    prueba.assertValueEqual(mapa.lugares().stream().map(RedDelCelular.EnElMapa::nombre).toList(), List.of("la fuente"), "lugares");
                    Celular.pedir(jugador, Aplicacion.VECINOS.ordinal());
                    prueba.assertValueEqual(llego(prueba, jugador, RedDelCelular.Vecinos.class).todos().getFirst().vive(), "la Casa Azul", "casa de Nora");
                    Celular.pedir(jugador, Aplicacion.AVISOS.ordinal());
                    llego(prueba, jugador, RedDelCelular.Avisos.class);
                })
                .thenExecute(() -> Ajustes.EDITORES.set(List.of()))
                .thenSucceed();
    }

    /** Se graba y se cancela sin comandos, y quien no tiene permiso no puede nada. */
    @GameTest(template = PATIO, batch = "celular_permiso", timeoutTicks = 100)
    public static void soloLoUsaQuienTienePermiso(GameTestHelper prueba) {
        Ajustes.EDITORES.set(List.of("Falso0"));
        var escenario = conCasa(prueba);
        JugadorFalso editor = escenario.jugador(5.5, 11.5);
        JugadorFalso otro = escenario.jugador(7.5, 11.5);
        prueba.runAfterDelay(5, () -> {
            Celular.trazar(editor, Paso.GRABAR.ordinal(), "");
            prueba.assertTrue(llego(prueba, editor, RedDelCelular.Trazo.class).grabando(), "No empezó a grabar: " + editor.delEditor);
            Celular.trazar(editor, Paso.CANCELAR.ordinal(), "");
            prueba.assertFalse(llego(prueba, editor, RedDelCelular.Trazo.class).grabando(), "No canceló");
            Celular.trazar(editor, 99, "");
            Celular.foto(otro);
            prueba.assertTrue(otro.ultimo(RedDelCelular.Visto.class) == null, "Le contestó a quien no tiene permiso");
            prueba.assertTrue(llego(prueba, otro, RedDelCelular.Noticia.class).esError(), "No le dijo por qué");
            Ajustes.EDITORES.set(List.of());
            prueba.succeed();
        });
    }
}
