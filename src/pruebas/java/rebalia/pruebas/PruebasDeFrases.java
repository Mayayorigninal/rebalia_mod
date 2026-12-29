package rebalia.pruebas;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;
import rebalia.mod.Registros;
import rebalia.mod.charla.HistorialGuardado;
import rebalia.mod.charla.Recordador;
import rebalia.mod.charla.RedDeFrases;
import rebalia.mod.charla.RedDeVecinos;
import rebalia.mod.dialogo.Historial;
import rebalia.mod.dialogo.LectorDeCorrecciones;
import rebalia.mod.dialogo.NotaDeFrase;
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

    @GameTest(template = PATIO, batch = "historial", timeoutTicks = PACIENCIA)
    public static void loQueSeHanDichoSeLeeYSeCorrige(GameTestHelper prueba) {
        var escenario = conNora(prueba, List.of("Falso0"));
        var ana = escenario.jugador(11.5, 13.5);
        ana.setData(Registros.HISTORIAL, new Historial());
        prueba.startSequence().thenIdle(20).thenExecute(() -> {
            ana.hablarCon(escenario.cuerpo("nora"));
            var quien = ana.ultimo(RedDeVecinos.DeQuien.class);
            prueba.assertTrue(quien.turno() == ana.ventana.turno() && quien.nombre().equals("Nora"), "No dice quién es: " + quien);
            prueba.assertValueEqual(quien.datos().getFirst().texto(), "Sin trabajo", "trabajo");
            ana.elegir(0);
            Recordador.pedir(ana, "");
            Recordador.pedir(ana, quien.clave());
            ana.leer();
            prueba.assertValueEqual(ana.ultimo(RedDeVecinos.Conocidos.class).todos().getFirst().nombre(), "Nora", "con quién ha hablado");
            var lineas = ana.ultimo(RedDeVecinos.Historial.class).lineas();
            prueba.assertValueEqual(lineas.stream().map(una -> una.quien() + ": " + una.texto().getString()).filter(una -> !una.contains("*")).toList().toString(),
                    "[Nora: Hola, Falso0., : Adiós.]", "lo que se dijeron");
            var trozo = lineas.getFirst().trozos().getFirst();
            ana.delEditor.clear();
            MesaDeFrases.corregir(ana, new RedDeFrases.Corregir(trozo.numero(), RedDeFrases.CAMBIAR, "Buenas."));
        }).thenWaitUntil(() -> {
            ana.leer();
            prueba.assertTrue(ana.ultimo(RedDeFrases.Corregida.class) != null, "Todavía no contesta");
        }).thenExecute(() -> {
            prueba.assertValueEqual(ana.ultimo(RedDeFrases.Corregida.class).error(), "", "error");
            ana.hablarCon(escenario.cuerpo("nora"));
            prueba.assertValueEqual(ana.leDicen(), "Buenas.", "la próxima vez");
            var guardado = HistorialGuardado.CODEC.encodeStart(NbtOps.INSTANCE, ana.getData(Registros.HISTORIAL)).getOrThrow();
            prueba.assertValueEqual(HistorialGuardado.CODEC.parse(NbtOps.INSTANCE, guardado).getOrThrow().enOrden(),
                    ana.getData(Registros.HISTORIAL).enOrden(), "lo que queda en su archivo");
        }).thenSucceed();
    }

    /** Lo que pasó de verdad se enseña aparte de lo que dicen. */
    @GameTest(template = PATIO, batch = "lo_que_paso", timeoutTicks = PACIENCIA)
    public static void loQuePasaNoEsDialogo(GameTestHelper prueba) {
        var escenario = conNora(prueba, List.of());
        escenario.escribir("npcs/nora.yml", "nombre: Nora\ntipo: aldeano\nagenda: [{hora: 6:00, hacer: esperar, en: aqui}]\n"
                + "dialogo: {a: {texto: Hola., opciones: [{texto: ¿Me das pan?, hacer: {dar: minecraft:bread, cantidad: 2}, ir_a: b}]}, b: {texto: Toma.}}\n");
        escenario.cargar();
        var ana = escenario.jugador(11.5, 13.5);
        ana.setData(Registros.HISTORIAL, new Historial());
        prueba.startSequence().thenIdle(20).thenExecute(() -> {
            ana.hablarCon(escenario.cuerpo("nora"));
            prueba.assertTrue(ana.ultimo(RedDeVecinos.DeQuien.class).datos().stream().anyMatch(uno -> uno.icono().equals("personalidad")), "No dice cómo es");
            var chiste = ana.ventana.acciones().stream().filter(una -> una.id().equals("chiste")).findFirst().orElseThrow();
            RebaliaMod.charlas().contestar(ana, ana.ventana.turno(), chiste.numero());
            ana.leer();
            prueba.assertValueEqual(ocurrido(ana), "[Le contaste un chiste a Nora]", "lo que pasó");
            ana.elegir(0);
            prueba.assertValueEqual(ocurrido(ana), "[Nora te dio 2 × Bread]", "lo que le dio");
            var poblacion = RebaliaMod.poblacion();
            poblacion.sentidos().paso("golpe", ana, poblacion.vecino("nora"));
            Recordador.pedir(ana, ana.ultimo(RedDeVecinos.DeQuien.class).clave());
            ana.leer();
            var tipos = ana.ultimo(RedDeVecinos.Historial.class).lineas().stream().map(una -> una.tipo().equals("evento") ? una.texto().getString() : una.tipo()).toList();
            prueba.assertValueEqual(tipos.toString(), "[dicho, Le contaste un chiste a Nora, dicho, jugador, Nora te dio 2 × Bread, dicho, Le pegaste a Nora]", "el historial");
            // Cada frase con lo que sentía entonces. Por qué la dijo es solo para quien puede editar.
            var primera = ana.ultimo(RedDeVecinos.Historial.class).lineas().getFirst();
            prueba.assertValueEqual(primera.estaba().stream().map(uno -> uno.icono().replaceAll("_.*", "")).toList().toString(), "[humor, personalidad, tono, trato]", "cómo estaba");
            Ajustes.EDITORES.set(List.of("Falso0"));
            var antes = ana.getData(Registros.HISTORIAL);
            var guardado = HistorialGuardado.CODEC.encodeStart(NbtOps.INSTANCE, antes).getOrThrow();
            ana.setData(Registros.HISTORIAL, HistorialGuardado.CODEC.parse(NbtOps.INSTANCE, guardado).getOrThrow());
            prueba.assertValueEqual(ana.getData(Registros.HISTORIAL).enOrden(), antes.enOrden(), "lo que queda en su archivo");
            Recordador.pedir(ana, "nora");
            ana.leer();
            prueba.assertValueEqual(ana.ultimo(RedDeVecinos.Historial.class).lineas().getFirst().estaba().getLast().icono(), "porque", "lo que ve quien edita");
        }).thenSucceed();
    }

    /** Sin cambiar la frase, se guarda qué tiene de malo y todo lo que hace falta para entenderlo después. */
    @GameTest(template = PATIO, batch = "explicar_frase", timeoutTicks = PACIENCIA)
    public static void seExplicaQueTieneDeMalo(GameTestHelper prueba) {
        var escenario = conNora(prueba, List.of("Falso0"));
        escenario.escribir("npcs/nora.yml", "nombre: Nora\ntipo: aldeano\nagenda: [{hora: 6:00, hacer: esperar, en: aqui}]\n"
                + "dialogo: {a: {texto: Hola., opciones: [{texto: ¿Qué tal?, ir_a: b}]}, b: {texto: \"Bien, {jugador}.\"}}\n");
        escenario.cargar();
        var ana = escenario.jugador(11.5, 13.5);
        ana.setData(Registros.HISTORIAL, new Historial());
        int[] numero = new int[1];
        prueba.startSequence().thenIdle(20).thenExecute(() -> {
            ana.hablarCon(escenario.cuerpo("nora"));
            ana.elegir(0);
            numero[0] = ana.ultimo(RedDeFrases.Corregibles.class).trozos().getFirst().numero();
            ana.delEditor.clear();
            MesaDeFrases.corregir(ana, new RedDeFrases.Corregir(numero[0], RedDeFrases.SOLO_NOTA, ""));
            ana.leer();
            prueba.assertTrue(ana.ultimo(RedDeFrases.Corregida.class).error().contains("Falta decir"), "Aceptó una nota vacía");
            ana.delEditor.clear();
            MesaDeFrases.corregir(ana, new RedDeFrases.Corregir(numero[0], RedDeFrases.SOLO_NOTA, "", List.of(0, 2, 99), "Muy seca:\n nos llevamos bien"));
        }).thenWaitUntil(() -> prueba.assertTrue(ana.ultimo(RedDeFrases.Corregida.class) != null, "Todavía no contesta")).thenExecute(() -> {
            var quedo = ana.ultimo(RedDeFrases.Corregida.class);
            prueba.assertValueEqual(quedo.error() + quedo.entera().getString(), "Bien, Falso0.", "la frase sigue igual");
            prueba.assertValueEqual(enDisco(), "", "correcciones");
            String notas = enDisco(NotaDeFrase.ARCHIVO);
            for (String algo : List.of("npc: Nora", "frase: \"Bien, {jugador}.\"", "dicho: \"Bien, Falso0.\"", "No va con su personalidad", "Suena a IA",
                    "nota: \"Muy seca: nos llevamos bien\"", "- \"Nora: Hola.\"", "- \"Jugador: ¿Qué tal?\"", "estaba:", "anoto: Falso0")) {
                prueba.assertTrue(notas.contains(algo), "Falta «" + algo + "» en: " + notas);
            }
            ana.delEditor.clear();
            MesaDeFrases.corregir(ana, new RedDeFrases.Corregir(numero[0], RedDeFrases.CAMBIAR, "Bien, ¿y tú?", List.of(3), ""));
        }).thenWaitUntil(() -> prueba.assertTrue(ana.ultimo(RedDeFrases.Corregida.class) != null, "Todavía no contesta")).thenExecute(() -> {
            String notas = enDisco(NotaDeFrase.ARCHIVO);
            prueba.assertTrue(notas.contains("quedo: \"Bien, ¿y tú?\"") && notas.contains("Se repite") && !notas.contains("Suena a IA")
                    && notas.split("- id:").length == 2, "No la reemplazó: " + notas);
        }).thenSucceed();
    }

    private static String ocurrido(JugadorFalso jugador) {
        return jugador.ultimo(RedDeVecinos.DeQuien.class).ocurrido().stream().map(Component::getString).toList().toString();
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
            Recordador.pedir(ana, "nora");
            ana.leer();
            var lineas = ana.ultimo(RedDeVecinos.Historial.class).lineas();
            prueba.assertTrue(!lineas.isEmpty() && lineas.stream().allMatch(una -> una.trozos().isEmpty()), "Puede leer, pero no corregir: " + lineas);
            prueba.runAfterDelay(20, () -> {
                prueba.assertValueEqual(enDisco(), "", "correcciones");
                prueba.succeed();
            });
        });
    }

    private static String enDisco() {
        return enDisco(LectorDeCorrecciones.ARCHIVO);
    }

    private static String enDisco(String archivo) {
        try {
            var ruta = Archivador.carpeta().resolve(archivo);
            return Files.exists(ruta) ? Files.readString(ruta) : "";
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }
}
