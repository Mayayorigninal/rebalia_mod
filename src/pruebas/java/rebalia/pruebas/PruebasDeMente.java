package rebalia.pruebas;

import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rebalia.mod.RebaliaMod;
import rebalia.mod.charla.Red;
import rebalia.mod.mente.Emocion;
import rebalia.mod.mente.Interior;
import rebalia.mod.poblacion.Arbol;

/** Lo que sienten los NPCs por lo que pasa en el mundo. Cómo funciona por dentro se prueba sin Minecraft, en «PuebloTest». */
@GameTestHolder(RebaliaMod.ID)
@PrefixGameTestTemplate(false)
public final class PruebasDeMente {
    private static final String PATIO = "patio";

    private PruebasDeMente() {
    }

    private static Escenario conDosVecinas(GameTestHelper prueba, String deNora) {
        var escenario = new Escenario(prueba, "12:00");
        escenario.escribir("caminos/patio.yml", "puntos:\n  uno: {en: @11.5,11.5, mira: 0}\n  dos: {en: @14.5,11.5, mira: 0}\n");
        escenario.escribir("npcs/nora.yml", "nombre: Nora\nagenda: [{hora: 6:00, hacer: esperar, en: uno}]\n" + (deNora.startsWith("tipo") ? "" : "tipo: aldeano\n") + deNora);
        escenario.escribir("npcs/lola.yml", "nombre: Lola\ntipo: aldeano\nmortal: sí\nal_morir: nadie\nagenda: [{hora: 6:00, hacer: esperar, en: dos}]\n"
                + "lazos: {nora: {es: hermana, aprecio: 80}}\n");
        escenario.cargar();
        escenario.poblacion().mentes().olvidarTodo(escenario.poblacion());
        return escenario;
    }

    private static Interior interior(Escenario escenario, String quien, JugadorFalso jugador) {
        return escenario.poblacion().mentes().interior(escenario.poblacion().vecino(quien), jugador);
    }

    @GameTest(template = PATIO, batch = "ofendida")
    public static void aQuienLePegasYaNoTeAtiende(GameTestHelper prueba) {
        var escenario = conDosVecinas(prueba, "caracter: {genio: alto, bondad: bajo}\ndialogo: {a: {texto: Hola., opciones: [{texto: Adiós.}]}}\n");
        var ana = escenario.jugador(11.5, 13.5);
        prueba.runAfterDelay(20, () -> {
            ana.hablarCon(escenario.cuerpo("nora"));
            prueba.assertValueEqual(ana.leDicen(), "Hola.", "antes");
            prueba.assertTrue(ana.ventana.opciones().stream().anyMatch(una -> una.texto().getString().contains("Cómo estás")), "No se le puede preguntar");
            for (int i = 0; i < 3; i++) {
                escenario.poblacion().sentidos().paso("golpe", ana, escenario.poblacion().vecino("nora"));
            }
            var suyo = interior(escenario, "nora", ana);
            prueba.assertTrue(suyo.cuantoLoQuiere() < -20, "No le guarda rencor: " + suyo.cuantoLoQuiere());
            prueba.assertTrue(interior(escenario, "lola", ana).cuantoLoQuiere() < 0, "A su hermana, que lo vio, le dio igual");
            ana.hablarCon(escenario.cuerpo("nora"));
            prueba.assertFalse(ana.leDicen().equals("Hola."), "La atendió como si nada");
            prueba.succeed();
        });
    }

    /** El menú viaja con la charla, y lo que la computadora mande de más no pasa. */
    @GameTest(template = PATIO, batch = "menu")
    public static void elMenuDeAcciones(GameTestHelper prueba) {
        var escenario = conDosVecinas(prueba, "edad: 10\ndialogo: {a: {texto: Hola., opciones: [{texto: Adiós.}]}}\n");
        var ana = escenario.jugador(13, 13.5);
        prueba.runAfterDelay(20, () -> {
            ana.hablarCon(escenario.cuerpo("nora"));
            var deNina = ana.ventana.acciones().stream().map(Red.Accion::id).toList();
            prueba.assertTrue(deNina.contains("chiste") && !deNina.contains("coquetear") && !deNina.contains("besar") && !deNina.contains("abrazar"), "A una niña: " + deNina);
            ana.contestar(1006);
            prueba.assertValueEqual(ana.leDicen(), "Hola.", "lo que no está en el menú");
            ana.hablarCon(escenario.cuerpo("lola"));
            var abrazo = ana.ventana.acciones().stream().filter(una -> una.id().equals("abrazar")).findFirst().orElseThrow();
            int turno = ana.ventana.turno();
            ana.contestar(abrazo.numero());
            prueba.assertTrue(ana.ventana.turno() != turno && !ana.leDicen().equals("…"), "No contestó al abrazo");
            prueba.assertTrue(interior(escenario, "lola", ana).mente().loDicho(interior(escenario, "lola", ana).oyente()).ultimo() != null, "No se enteró");
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "regalo")
    public static void unRegaloSeAceptaYGusta(GameTestHelper prueba) {
        var escenario = conDosVecinas(prueba, "dialogo: {a: {texto: Hola., opciones: [{texto: Toma., hacer: [{regalar: sí}], ir_a: b}]}, b: {texto: Gracias.}}\n");
        var ana = escenario.jugador(11.5, 13.5);
        ana.getInventory().clearContent();
        ana.getInventory().setItem(ana.getInventory().selected, new ItemStack(Items.CAKE, 2));
        prueba.runAfterDelay(20, () -> {
            double antes = interior(escenario, "nora", ana).cuantoLoQuiere();
            ana.hablarCon(escenario.cuerpo("nora"));
            ana.elegir(0);
            prueba.assertValueEqual(ana.getInventory().countItem(Items.CAKE), 1, "pasteles");
            prueba.assertTrue(interior(escenario, "nora", ana).cuantoLoQuiere() > antes, "No le gustó");
            // Lo que se guarda con el mundo, vuelto a leer, dice lo mismo.
            HolderLookup.Provider registros = escenario.nivel.registryAccess();
            CompoundTag guardado = escenario.poblacion().mentes().save(new CompoundTag(), registros);
            prueba.assertTrue(Arbol.leer(guardado).toString().contains("nora"), "No quedó guardada");
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "duelo", timeoutTicks = 200)
    public static void siMuereSuHermanaSePoneTriste(GameTestHelper prueba) {
        var escenario = conDosVecinas(prueba, "");
        var ana = escenario.jugador(11.5, 13.5);
        prueba.runAfterDelay(40, () -> {
            var zombi = PruebasDeCombate.soltar(escenario, EntityType.ZOMBIE, 14.5, 13.5);
            escenario.cuerpo("lola").hurt(escenario.nivel.damageSources().mobAttack(zombi), 100);
            zombi.discard();
            var siente = interior(escenario, "nora", ana).sentimiento();
            prueba.assertTrue(siente != null && !siente.emocion().esBuena(), "No le dolió: " + siente);
            prueba.assertTrue(interior(escenario, "nora", ana).mente().vivencias().stream().anyMatch(una -> una.emocion() == Emocion.TRISTEZA),
                    "No está triste");
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "deproposito")
    public static void quienNoTieneMenteSiempreAtiende(GameTestHelper prueba) {
        var escenario = conDosVecinas(prueba, "tipo: proposito\ndialogo: {a: {texto: Hola., opciones: [{texto: Adiós.}]}}\n");
        var ana = escenario.jugador(11.5, 13.5);
        prueba.runAfterDelay(20, () -> {
            for (int i = 0; i < 5; i++) {
                escenario.poblacion().sentidos().paso("golpe", ana, escenario.poblacion().vecino("nora"));
            }
            ana.hablarCon(escenario.cuerpo("nora"));
            prueba.assertValueEqual(ana.leDicen(), "Hola.", "saludo");
            prueba.assertValueEqual(ana.ventana.opciones().size(), 1, "opciones");
            prueba.succeed();
        });
    }
}
