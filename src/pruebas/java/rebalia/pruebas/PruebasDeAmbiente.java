package rebalia.pruebas;

import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;
import rebalia.mod.charla.Red;

/** Lo que los NPCs dicen sin que les hablen: saludos, frases y charlas entre ellos. */
@GameTestHolder(RebaliaMod.ID)
@PrefixGameTestTemplate(false)
public final class PruebasDeAmbiente {
    private static final String PATIO = "patio";

    private PruebasDeAmbiente() {
    }

    /** Nora mira al sur y Bruno está a dos bloques de ella. */
    private static Escenario conVecinos(GameTestHelper prueba, String hora, String hacer, String repertorio) {
        // Que hablen seguido, para no esperar minutos.
        Ajustes.PAUSA_ENTRE_FRASES.set(1);
        Ajustes.SILENCIO.set(0);
        var escenario = new Escenario(prueba, hora);
        escenario.escribir("caminos/patio.yml",
                "puntos:\n  aqui: {en: @11.5,11.5, mira: 0}\n  junto: {en: @13.5,11.5, mira: 0}\n");
        for (String[] quien : new String[][] {{"nora", "Nora Olmo", "aqui"}, {"bruno", "Bruno Valle", "junto"}}) {
            escenario.escribir("npcs/" + quien[0] + ".yml", """
                    nombre: %s
                    agenda: [{hora: 6:00, hacer: %s, en: %s}]
                    dialogo: {a: {texto: Dime., opciones: [{texto: Nada.}]}}
                    """.formatted(quien[1], hacer, quien[2]));
        }
        escenario.escribirAlFinal("npcs/nora.yml", repertorio);
        escenario.cargar();
        return escenario;
    }

    private static List<String> textos(JugadorFalso jugador, int como) {
        return jugador.oidos.stream().filter(uno -> uno.como() == como).map(uno -> uno.texto().getString()).toList();
    }

    @GameTest(template = PATIO, batch = "saluda", timeoutTicks = 300)
    public static void saludaUnaVezAQuienTieneEnfrente(GameTestHelper prueba) {
        var escenario = conVecinos(prueba, "12:00", "esperar", "saludos: ['Hola, {jugador}.']\n");
        var detras = escenario.jugador(11.5, 8.5);
        prueba.runAfterDelay(60, () -> {
            prueba.assertTrue(detras.oidos.isEmpty(), "Saludó a quien tiene a la espalda: " + detras.oidos);
            var lugar = escenario.en(11.5, 14.5);
            detras.llevar(lugar.x, lugar.y, lugar.z);
        });
        prueba.runAfterDelay(260, () -> {
            prueba.assertValueEqual(textos(detras, Red.Decir.SALUDO), List.of("Hola, Falso0."), "saludos");
            prueba.assertValueEqual(detras.oidos.getFirst().aQuien(), detras.getId(), "a quién");
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "platican", timeoutTicks = 500)
    public static void dosVecinosHablanPorTurnosYNoRepiten(GameTestHelper prueba) {
        var escenario = conVecinos(prueba, "12:00", "esperar",
                "charlas: [['Te ves cansado, {vecino}.', 'Dormí mal, {vecino}.', '¿Otra vez?']]\n");
        var ana = escenario.jugador(12.5, 15.5);
        prueba.runAfterDelay(450, () -> {
            prueba.assertValueEqual(textos(ana, Red.Decir.CHARLA),
                    List.of("Te ves cansado, Bruno.", "Dormí mal, Nora.", "¿Otra vez?"), "charla");
            int nora = escenario.cuerpo("nora").getId();
            int bruno = escenario.cuerpo("bruno").getId();
            prueba.assertValueEqual(ana.oidos.stream().map(Red.Decir::quien).toList(), List.of(nora, bruno, nora), "turnos");
            prueba.assertValueEqual(ana.oidos.stream().map(Red.Decir::aQuien).toList(), List.of(bruno, nora, bruno), "a quién");
            prueba.succeed();
        });
    }

    /** Solo el archivo de Nora dice que son familia. Bruno no dice su edad, así que cuenta como niño. */
    @GameTest(template = PATIO, batch = "madre_e_hijo", timeoutTicks = 1000)
    public static void unaMadreLeHablaASuHijo(GameTestHelper prueba) {
        var escenario = conVecinos(prueba, "12:00", "esperar", "");
        String comun = "tipo: aldeano\nagenda: [{hora: 6:00, hacer: esperar, en: %s}]\n";
        escenario.escribir("npcs/nora.yml", "nombre: Nora\nfrases: [Qué día.]\napariencia: {genero: mujer}\nlazos: {bruno: {es: hijo}}\n" + comun.formatted("aqui"));
        escenario.escribir("npcs/bruno.yml", "nombre: Bruno\n" + comun.formatted("junto"));
        escenario.cargar();
        var ana = escenario.jugador(12.5, 15.5);
        var piezas = RebaliaMod.poblacion().datos().reglas().piezas();
        prueba.succeedWhen(() -> {
            prueba.assertFalse(RebaliaMod.poblacion().mentes().de(RebaliaMod.poblacion().vecino("bruno")).esAdulto(), "Bruno debe contar como niño");
            var suyas = textos(ana, Red.Decir.CHARLA);
            prueba.assertTrue(piezas.de("p_abre").stream().anyMatch(una -> una.textos().stream().anyMatch(texto ->
                    suyas.contains(texto.replace("{o}", "a")) || suyas.contains(texto.replace("{o}", "o")))), "Dijeron " + suyas);
        });
    }

    @GameTest(template = PATIO, batch = "interrumpe", timeoutTicks = 400)
    public static void siLeHablasDejaLaCharla(GameTestHelper prueba) {
        var escenario = conVecinos(prueba, "12:00", "esperar", "charlas: [['Uno.', 'Dos.', 'Tres.', 'Cuatro.']]\n");
        var ana = escenario.jugador(12.5, 13.5);
        prueba.onEachTick(() -> {
            if (!ana.oidos.isEmpty() && ana.ventana == null) {
                ana.hablarCon(escenario.cuerpo("bruno"));
            }
        });
        prueba.runAfterDelay(350, () -> {
            prueba.assertValueEqual(textos(ana, Red.Decir.CHARLA), List.of("Uno."), "lo que alcanzó a decir");
            prueba.succeed();
        });
    }

    /** Los dos esperan su turno: nadie acapara la palabra. */
    @GameTest(template = PATIO, batch = "turnos", timeoutTicks = 300)
    public static void hablanTodos(GameTestHelper prueba) {
        var escenario = conVecinos(prueba, "12:00", "esperar", "");
        escenario.escribirAlFinal("npcs/nora.yml", "repertorio: varias\n");
        escenario.escribirAlFinal("npcs/bruno.yml", "repertorio: varias\n");
        escenario.escribir("repertorios/varias.yml", "frases: [Uno., Dos., Tres., Cuatro., Cinco., Seis.]\n");
        escenario.cargar();
        var ana = escenario.jugador(12.5, 17.5);
        prueba.runAfterDelay(280, () -> {
            prueba.assertValueEqual(ana.oidos.stream().map(Red.Decir::quien).distinct().count(), 2L, "cuántos hablaron");
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "callado", timeoutTicks = 200)
    public static void quienDuermeNoHabla(GameTestHelper prueba) {
        var escenario = conVecinos(prueba, "12:00", "dormir", "saludos: [Hola.]\nfrases: [Qué día.]\ncharlas: [[Uno., Dos.]]\n");
        var ana = escenario.jugador(11.5, 13.5);
        prueba.runAfterDelay(150, () -> {
            prueba.assertTrue(ana.oidos.isEmpty(), "Habló dormido: " + ana.oidos);
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "lluvia", timeoutTicks = 300)
    public static void hablaDeLoQuePasa(GameTestHelper prueba) {
        var escenario = conVecinos(prueba, "12:00", "esperar",
                "frases: [{si: {hora: 11:00-13:00}, texto: Ya hace hambre.}]\n");
        escenario.escribirAlFinal("npcs/nora.yml", "repertorio: pueblo\n");
        escenario.escribir("repertorios/pueblo.yml", "frases: [Aquí nunca pasa nada., {si: {hora: 18:00-20:00}, texto: Ya se va el sol.}]\n");
        escenario.escribir("repertorios/todos.yml", "frases: [Qué calor.]\n");
        escenario.cargar();
        var ana = escenario.jugador(11.5, 17.5);
        prueba.runAfterDelay(280, () -> {
            // Bruno también dice lo de «todos», así que solo cuenta lo de Nora.
            int nora = escenario.cuerpo("nora").getId();
            var dichas = ana.oidos.stream().filter(una -> una.quien() == nora).map(una -> una.texto().getString()).toList();
            prueba.assertTrue(dichas.size() >= 2 && dichas.getFirst().equals("Ya hace hambre."), "Dijo " + dichas);
            prueba.assertTrue(dichas.contains("Aquí nunca pasa nada.") && !dichas.contains("Ya se va el sol."), "Dijo " + dichas);
            prueba.succeed();
        });
    }
}
