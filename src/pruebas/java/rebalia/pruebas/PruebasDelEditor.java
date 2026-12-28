package rebalia.pruebas;

import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;
import rebalia.mod.apariencia.Prenda;
import rebalia.mod.datos.Copias;
import rebalia.mod.datos.Guardador;
import rebalia.mod.datos.Guardador.Fin;
import rebalia.mod.datos.Indice;
import rebalia.mod.datos.Problema;
import rebalia.mod.datos.Punto;
import rebalia.mod.editor.Mesa;
import rebalia.mod.editor.RedDelEditor;
import rebalia.mod.poblacion.Archivador;

/** Lo que el servidor hace cuando alguien crea o cambia un NPC desde el juego. */
@GameTestHolder(RebaliaMod.ID)
@PrefixGameTestTemplate(false)
public final class PruebasDelEditor {
    private static final String PATIO = "patio";
    private static final int PACIENCIA = 20_000;

    private PruebasDelEditor() {
    }

    /** Nora está a un bloque de quien edita. */
    private static Escenario conNora(GameTestHelper prueba) {
        Ajustes.EDITORES.set(List.of("Falso0"));
        var escenario = new Escenario(prueba, "12:00");
        escenario.escribir("caminos/patio.yml", "puntos:\n  aqui: {en: @11.5,11.5, mira: 0}\n");
        escenario.escribir("npcs/nora.yml", """
                # Cuida el patio.
                nombre: Nora
                agenda: [{hora: 6:00, hacer: esperar, en: aqui}]
                """);
        escenario.cargar();
        return escenario;
    }

    private static String enDisco(String archivo) {
        Path ruta = Archivador.carpeta().resolve(archivo);
        try {
            return Files.exists(ruta) ? Files.readString(ruta) : null;
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    private static <T> T llego(GameTestHelper prueba, JugadorFalso jugador, Class<T> clase) {
        T mensaje = jugador.ultimo(clase);
        prueba.assertTrue(mensaje != null, "Todavía no llega " + clase.getSimpleName() + ": " + jugador.delEditor);
        return mensaje;
    }

    private static void guardar(JugadorFalso jugador, String archivo, String huella, String texto) {
        jugador.delEditor.clear();
        Mesa.guardar(jugador, new RedDelEditor.Guardar(archivo, huella, Optional.ofNullable(texto)));
    }

    private static void esperarFin(GameTestHelper prueba, JugadorFalso jugador, Fin fin) {
        var respuesta = llego(prueba, jugador, RedDelEditor.Respuesta.class);
        prueba.assertValueEqual(Fin.values()[respuesta.fin()], fin, "cómo terminó: " + respuesta.problemas());
    }

    @GameTest(template = PATIO, batch = "editor_guarda", timeoutTicks = PACIENCIA)
    public static void agacharseYHacerClicAbreYLoGuardadoSeVe(GameTestHelper prueba) {
        var escenario = conNora(prueba);
        var ana = escenario.jugador(11.5, 13.5);
        prueba.startSequence()
                .thenWaitUntil(() -> prueba.assertTrue(escenario.cuerpo("nora") != null, "Nora no aparece"))
                .thenExecute(() -> ana.tocar(escenario.cuerpo("nora"), true))
                .thenWaitUntil(() -> llego(prueba, ana, RedDelEditor.Archivo.class))
                .thenExecute(() -> {
                    var abierto = ana.ultimo(RedDelEditor.Archivo.class);
                    prueba.assertValueEqual(abierto.archivo(), "npcs/nora.yml", "archivo");
                    guardar(ana, abierto.archivo(), abierto.huella(), abierto.texto().replace("Nora", "Nora Olmo"));
                })
                .thenWaitUntil(() -> esperarFin(prueba, ana, Fin.GUARDADO))
                .thenExecute(() -> {
                    prueba.assertValueEqual(escenario.poblacion().vecino("nora").ficha().nombre(), "Nora Olmo", "nombre en uso");
                    prueba.assertTrue(enDisco("npcs/nora.yml").startsWith("# Cuida el patio."), "Se perdió el comentario");
                    Mesa.pedir(ana, new RedDelEditor.Pedir("npcs/nora.yml", ""));
                })
                .thenWaitUntil(() -> llego(prueba, ana, RedDelEditor.Archivo.class))
                .thenExecute(() -> {
                    var copias = ana.ultimo(RedDelEditor.Archivo.class).copias();
                    prueba.assertValueEqual(copias.size(), 1, "copias");
                    ana.delEditor.clear();
                    Mesa.pedir(ana, new RedDelEditor.Pedir("npcs/nora.yml", copias.getFirst().nombre()));
                })
                .thenWaitUntil(() -> llego(prueba, ana, RedDelEditor.Archivo.class))
                .thenExecute(() -> prueba.assertTrue(ana.ultimo(RedDelEditor.Archivo.class).texto().contains("nombre: Nora\n"),
                        "La copia no dice lo de antes"))
                .thenSucceed();
    }

    @GameTest(template = PATIO, batch = "editor_rechaza", timeoutTicks = PACIENCIA)
    public static void loMalEscritoOViejoNoSeGuarda(GameTestHelper prueba) {
        var escenario = conNora(prueba);
        var ana = escenario.jugador(11.5, 13.5);
        String antes = enDisco("npcs/nora.yml");
        prueba.startSequence()
                .thenExecute(() -> guardar(ana, "npcs/nora.yml", "vieja", antes))
                .thenWaitUntil(() -> esperarFin(prueba, ana, Fin.CAMBIO_MIENTRAS))
                .thenExecute(() -> guardar(ana, "npcs/nora.yml", Guardador.huella(antes), antes.replace("aqui", "alla")))
                .thenWaitUntil(() -> esperarFin(prueba, ana, Fin.RECHAZADO))
                .thenExecute(() -> {
                    prueba.assertValueEqual(enDisco("npcs/nora.yml"), antes, "archivo");
                    guardar(ana, "npcs/../../ops.yml", "", "nombre: X");
                })
                .thenWaitUntil(() -> prueba.assertTrue(llego(prueba, ana, RedDelEditor.Noticia.class).esError(), "Lo dejó"))
                .thenSucceed();
    }

    @GameTest(template = PATIO, batch = "editor_permiso", timeoutTicks = PACIENCIA)
    public static void sinPermisoNoSePuedeNada(GameTestHelper prueba) {
        var escenario = conNora(prueba);
        escenario.jugador(11.5, 13.5);
        var intruso = escenario.jugador(11.5, 14.5);
        String antes = enDisco("npcs/nora.yml");
        prueba.startSequence()
                .thenExecute(() -> {
                    guardar(intruso, "npcs/nora.yml", Guardador.huella(antes), null);
                    Mesa.crear(intruso, new RedDelEditor.Crear("Otro", ""));
                    Mesa.pedir(intruso, new RedDelEditor.Pedir("npcs/nora.yml", ""));
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    prueba.assertValueEqual(enDisco("npcs/nora.yml"), antes, "archivo");
                    prueba.assertTrue(enDisco("npcs/otro.yml") == null, "Creó un NPC sin permiso");
                    prueba.assertTrue(intruso.ultimo(RedDelEditor.Archivo.class) == null, "Leyó un archivo sin permiso");
                    escenario.comando(intruso, "rebalia editores agregar Falso1");
                    Mesa.pedir(intruso, new RedDelEditor.Pedir("npcs/nora.yml", ""));
                })
                .thenWaitUntil(() -> llego(prueba, intruso, RedDelEditor.Archivo.class))
                .thenSucceed();
    }

    @GameTest(template = PATIO, batch = "editor_crea", timeoutTicks = PACIENCIA)
    public static void creaCopiaYBorra(GameTestHelper prueba) {
        var escenario = conNora(prueba);
        var ana = escenario.jugador(15.5, 13.5);
        prueba.startSequence()
                .thenExecute(() -> Mesa.crear(ana, new RedDelEditor.Crear("Iñigo Peña", "")))
                .thenWaitUntil(() -> llego(prueba, ana, RedDelEditor.Archivo.class))
                .thenWaitUntil(() -> prueba.assertTrue(escenario.estaEn("inigo_pena", 15.5, 13.5), "No apareció donde se creó"))
                .thenExecute(() -> {
                    prueba.assertValueEqual(ana.ultimo(RedDelEditor.Archivo.class).archivo(), "npcs/inigo_pena.yml", "archivo");
                    ana.delEditor.clear();
                    Mesa.crear(ana, new RedDelEditor.Crear("Nora", "npcs/nora.yml"));
                })
                .thenWaitUntil(() -> llego(prueba, ana, RedDelEditor.Archivo.class))
                .thenExecute(() -> {
                    prueba.assertTrue(enDisco("npcs/nora_2.yml").contains("en: aqui"), "La copia no tiene su rutina");
                    guardar(ana, "npcs/nora.yml", Guardador.huella(enDisco("npcs/nora.yml")), null);
                })
                .thenWaitUntil(() -> esperarFin(prueba, ana, Fin.GUARDADO))
                .thenExecute(() -> {
                    prueba.assertTrue(escenario.poblacion().vecino("nora") == null, "Nora sigue en el pueblo");
                    ana.delEditor.clear();
                    Mesa.marcar(ana, "fuente");
                })
                .thenWaitUntil(() -> prueba.assertTrue(llego(prueba, ana, RedDelEditor.Catalogo.class).indice().puntos().stream()
                        .anyMatch(punto -> punto.nombre().equals("fuente")), "No está el lugar nuevo"))
                .thenSucceed();
    }

    /** En un solo jugador los mensajes no se convierten en bytes, así que un campo mal escrito solo fallaría en un servidor. */
    @GameTest(template = PATIO, batch = "editor_red")
    public static void losMensajesLleganIguales(GameTestHelper prueba) {
        var escenario = conNora(prueba);
        var nora = escenario.poblacion().vecino("nora").ficha();
        var indice = new Indice(List.of(new Indice.Persona("nora", "npcs/nora.yml", "Nora", "Vigía", nora.apariencia()),
                new Indice.Persona("roto", "npcs/roto.yml", "roto", "", null)),
                List.of(new Indice.Suelto("oficio", "agendas/oficio.yml", 2, List.of("mesa", "cama"))),
                List.of(new Indice.Suelto("mercado", "dias/mercado.yml", 0, List.of())), List.of(), List.of(), List.of(),
                List.of(new Indice.Suelto("gracias", "cartas/gracias.yml", 1, List.of())),
                List.of(new Indice.Suelto("paz", "", 0, List.of("vivir en paz"))), List.of(new Indice.Suelto("lampara", "", 0, List.of("la Lámpara"))),
                List.of(new Indice.Suelto("casa_3", "casas/centro.yml", 2, List.of("la Casa 3"))),
                List.of(new Punto("plaza", "minecraft:overworld", 0.5, 64, -3.5, Float.NaN, 0, false)),
                List.of(new Prenda("capa", "prendas/capa.yml", "Capa", Prenda.Tipo.SKIN, "todos", List.of("gala"), "Ana", "12345678", true)),
                List.of(new Indice.Persona("vigia", "apariencias/vigia.yml", "Vigía", "", nora.apariencia())));
        ida(prueba, RedDelEditor.Catalogo.CODEC, new RedDelEditor.Catalogo(indice, true));
        ida(prueba, RedDelEditor.Archivo.CODEC, new RedDelEditor.Archivo("npcs/nora.yml", "h", "ñ".repeat(Guardador.LARGO_MAXIMO), true,
                List.of(new Copias.Copia("a.yml", "2026-01-01 10:00", "Ana"))));
        ida(prueba, RedDelEditor.Respuesta.CODEC, new RedDelEditor.Respuesta("npcs/nora.yml", 1, "h",
                List.of(new Problema("npcs/nora.yml", 3, "falta algo", true))));
        ida(prueba, RedDelEditor.Noticia.CODEC, new RedDelEditor.Noticia("Listo", false));
        ida(prueba, RedDelEditor.Subida.CODEC, new RedDelEditor.Subida("propia/capa", 2));
        ida(prueba, RedDelEditor.Sacados.CODEC, new RedDelEditor.Sacados(List.of("Ana Olmo", "Gil Arroyo"), 1));
        ida(prueba, RedDelEditor.SacarVarios.CODEC, new RedDelEditor.SacarVarios("npcs/nora.yml", 20, 1, true));
        ida(prueba, RedDelEditor.Pedir.CODEC, new RedDelEditor.Pedir("npcs/nora.yml", "a.yml"));
        ida(prueba, RedDelEditor.Guardar.CODEC, new RedDelEditor.Guardar("npcs/nora.yml", "h", Optional.of("ñ".repeat(Guardador.LARGO_MAXIMO))));
        ida(prueba, RedDelEditor.Guardar.CODEC, new RedDelEditor.Guardar("npcs/nora.yml", "h", Optional.empty()));
        ida(prueba, RedDelEditor.Crear.CODEC, new RedDelEditor.Crear("Nora", ""));
        ida(prueba, RedDelEditor.MarcarLugar.CODEC, new RedDelEditor.MarcarLugar("fuente"));
        prueba.succeed();
    }

    private static <T> void ida(GameTestHelper prueba, StreamCodec<RegistryFriendlyByteBuf, T> codec, T mensaje) {
        var bytes = new RegistryFriendlyByteBuf(Unpooled.buffer(), prueba.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        codec.encode(bytes, mensaje);
        prueba.assertValueEqual(codec.decode(bytes), mensaje, "lo que llegó");
        prueba.assertValueEqual(bytes.readableBytes(), 0, "bytes sin leer de " + mensaje.getClass().getSimpleName());
    }
}
