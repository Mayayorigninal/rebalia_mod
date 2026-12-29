package rebalia.pruebas;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;
import rebalia.mod.Registros;
import rebalia.mod.datos.Hora;
import rebalia.mod.datos.Problema;
import rebalia.mod.dialogo.Memoria;
import rebalia.mod.entidad.NpcEntity;
import rebalia.mod.poblacion.Archivador;

/** Hablar con los NPCs: lo que dan, lo que piden, lo que recuerdan y cómo se portan mientras. */
@GameTestHolder(RebaliaMod.ID)
@PrefixGameTestTemplate(false)
public final class PruebasDeHablar {
    private static final String PATIO = "patio";

    private PruebasDeHablar() {
    }

    /** Nora, quieta en medio del patio, con ese diálogo. */
    private static Escenario conDialogo(GameTestHelper prueba, String dialogo) {
        var escenario = new Escenario(prueba, "12:00");
        escenario.escribir("caminos/patio.yml", "puntos:\n  centro: {en: @11.5,11.5, mira: 0}\n");
        escenario.escribir("npcs/nora.yml", """
                nombre: Nora
                agenda:
                  - {hora: 6:00, hacer: esperar, en: centro}
                  - {hora: 22:00, hacer: dormir, en: centro}
                """ + dialogo);
        return escenario;
    }

    private static int cuantos(ServerPlayer jugador, Item objeto) {
        return jugador.getInventory().countItem(objeto);
    }

    @GameTest(template = PATIO, batch = "pan")
    public static void regalaElPanUnaSolaVezAunqueSeReinicie(GameTestHelper prueba) {
        var escenario = conDialogo(prueba, """
                entrada:
                  - {si: {recuerda: pan_regalado}, ir_a: otra_vez}
                  - ir_a: saludo
                dialogo:
                  saludo:
                    texto: "Hola, {jugador}."
                    opciones:
                      - {texto: "¿Me regalas un pan?", ir_a: regalo}
                      - {texto: "Adiós.", cerrar: sí}
                  regalo:
                    texto: "Toma dos."
                    al_entrar: {una_vez: pan_regalado, hacer: [{dar: minecraft:bread, cantidad: 2}]}
                  otra_vez: {texto: "Ya te di."}
                """);
        escenario.cargar();
        var ana = escenario.jugador(11.5, 13.5);
        ana.getInventory().clearContent();
        ana.setData(Registros.MEMORIA, new Memoria());
        prueba.runAfterDelay(20, () -> {
            ana.hablarCon(escenario.cuerpo("nora"));
            prueba.assertValueEqual(ana.leDicen(), "Hola, Falso0.", "saludo");
            int viejo = ana.ventana.turno();
            ana.elegir(0);
            prueba.assertValueEqual(ana.leDicen(), "Toma dos.", "regalo");
            prueba.assertTrue(!RebaliaMod.charlas().contestar(ana, viejo, 0), "Aceptó una respuesta vieja");
            ana.hablarCon(escenario.cuerpo("nora"));
            prueba.assertValueEqual(ana.leDicen(), "Ya te di.", "segunda vez");
            prueba.assertValueEqual(cuantos(ana, Items.BREAD), 2, "panes");

            var alMorir = new ServerPlayer(ana.server, ana.serverLevel(), ana.getGameProfile(), ana.clientInformation());
            alMorir.restoreFrom(ana, false);
            prueba.assertTrue(alMorir.getData(Registros.MEMORIA).buscar("pan_regalado") != null, "Lo olvidó al morir");
            // Salir guarda su archivo y volver lo lee, igual que cuando se reinicia el servidor.
            ana.desconectar();
        });
        JugadorFalso[] vuelve = new JugadorFalso[1];
        prueba.runAfterDelay(30, () -> vuelve[0] = escenario.jugadorQueVuelve("Falso0", 11.5, 13.5));
        prueba.runAfterDelay(60, () -> {
            var otraVez = vuelve[0];
            otraVez.hablarCon(escenario.cuerpo("nora"));
            prueba.assertValueEqual(otraVez.leDicen(), "Ya te di.", "después de volver");
            prueba.assertValueEqual(cuantos(otraVez, Items.BREAD), 2, "panes después de volver");
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "trueque")
    public static void unTruequeNoTocaLoValioso(GameTestHelper prueba) {
        var escenario = conDialogo(prueba, """
                dialogo:
                  a:
                    texto: ¿Cambiamos?
                    opciones:
                      - texto: Sí
                        hacer: [{quitar: minecraft:iron_sword, cantidad: 2}, {dar: 'minecraft:bread[custom_name=''"Pan de Nora"'']', cantidad: 70}]
                        ir_a: a
                      - {texto: Leña, hacer: [{quitar: "#minecraft:logs"}]}
                """);
        escenario.cargar();
        var ana = escenario.jugador(11.5, 13.5);
        ana.getInventory().clearContent();
        var querida = new ItemStack(Items.IRON_SWORD);
        querida.set(DataComponents.CUSTOM_NAME, Component.literal("Colmillo"));
        ana.getInventory().add(querida.copy());
        ana.getInventory().add(new ItemStack(Items.IRON_SWORD));
        prueba.runAfterDelay(20, () -> {
            ana.hablarCon(escenario.cuerpo("nora"));
            prueba.assertTrue(ana.ventana.opciones().get(0).motivo().isEmpty(), "Tenía dos espadas y no lo dejó");
            prueba.assertValueEqual(ana.ventana.opciones().get(1).motivo().orElseThrow().getString().substring(0, 14),
                    "Necesitas 1 × ", "motivo");
            ana.getInventory().add(new ItemStack(Items.IRON_SWORD));
            ana.elegir(0);
            prueba.assertValueEqual(cuantos(ana, Items.IRON_SWORD), 1, "espadas");
            prueba.assertTrue(ana.getInventory().contains(querida), "Se llevó la que tenía nombre");
            prueba.assertValueEqual(cuantos(ana, Items.BREAD), 70, "panes");
            prueba.assertTrue(ana.getInventory().items.stream().filter(o -> o.is(Items.BREAD))
                    .allMatch(o -> o.getHoverName().getString().equals("Pan de Nora")), "El pan no trae su nombre");
            prueba.assertTrue(ana.ventana.opciones().getFirst().motivo().isPresent(), "Ya no le alcanza y no se bloqueó");
            ana.elegir(0);
            prueba.assertValueEqual(cuantos(ana, Items.IRON_SWORD), 1, "espadas al insistir");
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "detenerse", timeoutTicks = 500)
    public static void seDetieneAHablarYLuegoSigue(GameTestHelper prueba) {
        var escenario = Escenario.conCaminante(prueba);
        escenario.escribir("dialogos/hola.yml", "dialogo: {a: {texto: Hola}}\n");
        escenario.escribirAlFinal("npcs/nora.yml", "dialogo: hola\n");
        escenario.cargar();
        var ana = escenario.jugador(11.5, 14.5);
        double[] alEmpezar = new double[1];
        escenario.a("7:03", () -> {
            NpcEntity nora = escenario.cuerpo("nora");
            ana.llevar(nora.getX(), nora.getY(), nora.getZ() + 3);
            ana.hablarCon(nora);
            alEmpezar[0] = nora.getX();
        });
        escenario.a("7:05", () -> {
            NpcEntity nora = escenario.cuerpo("nora");
            prueba.assertTrue(ana.ventana != null, "Se cerró la ventana");
            prueba.assertTrue(Math.abs(nora.getX() - alEmpezar[0]) < 0.3, "No se detuvo");
            prueba.assertTrue(Math.abs(Mth.wrapDegrees(nora.getYRot())) < 10, "No volteó: mira a " + nora.getYRot());
            var lejos = escenario.en(2.5, 21.5);
            ana.llevar(lejos.x, lejos.y, lejos.z);
        });
        escenario.a("7:06", () -> {
            ana.tick();
            prueba.assertTrue(ana.ventana == null, "La ventana sigue abierta aunque se alejó");
        });
        escenario.a("7:20", () -> {
            prueba.assertTrue(escenario.estaEn("nora", 20.5, 11.5), "No siguió su camino");
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "enelchat", timeoutTicks = 200)
    public static void hablaEnElChat(GameTestHelper prueba) {
        var escenario = conDialogo(prueba, """
                mostrar: chat
                dialogo:
                  a:
                    lineas: ["*Bosteza.*", {como: Una voz, texto: "¡Nora!"}]
                    opciones: [{texto: "¿Quién fue?", ir_a: b}, {texto: Nada, si: {nivel: 900}, motivo: Muy pronto}]
                  b: {texto: Nadie.}
                """);
        escenario.cargar();
        var ana = escenario.jugador(11.5, 13.5);
        Ajustes.SIEMPRE_EN_VENTANA.set(false);
        prueba.runAfterDelay(20, () -> ana.hablarCon(escenario.cuerpo("nora")));
        prueba.runAfterDelay(25, () -> {
            prueba.assertTrue(ana.dijeron("Nora: Bosteza.") && !ana.dijeron("Una voz"), "Dijo: " + ana.mensajes);
            // Otro clic no empieza de nuevo: apura lo que faltaba.
            ana.hablarCon(escenario.cuerpo("nora"));
            prueba.assertTrue(ana.dijeron("Una voz: ¡Nora!") && ana.dijeron("[2] Nada (Muy pronto)"), "Dijo: " + ana.mensajes);
            String clic = ana.clics.getLast();
            escenario.comando(ana, clic.substring(1));
            prueba.assertTrue(ana.dijeron("Falso0: ¿Quién fue?"), "Dijo: " + ana.mensajes);
            escenario.comando(ana, clic.substring(1));
            prueba.assertTrue(ana.dijeron("Esa pregunta ya pasó"), "Dijo: " + ana.mensajes);
        });
        prueba.runAfterDelay(60, () -> {
            prueba.assertTrue(!RebaliaMod.charlas().estaHablando(ana), "La charla no terminó");
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "dormida")
    public static void dormidaNoContesta(GameTestHelper prueba) {
        var escenario = conDialogo(prueba, "dialogo: {a: {texto: Hola}}\n");
        escenario.cargar();
        escenario.nivel.setDayTime(Hora.aTicks("23:00"));
        var ana = escenario.jugador(11.5, 13.5);
        prueba.runAfterDelay(20, () -> {
            ana.hablarCon(escenario.cuerpo("nora"));
            prueba.assertTrue(ana.ventana == null && ana.dijeron("Nora está durmiendo"), "Dijo: " + ana.mensajes);
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "comandos")
    public static void losComandosTienenLimites(GameTestHelper prueba) {
        var escenario = conDialogo(prueba, """
                dialogo:
                  a:
                    texto: x
                    opciones:
                      - {texto: "1", hacer: [{comando: "tag {jugador} add amiga"}], ir_a: a}
                      - {texto: "2", hacer: [{comando: "/gamemode survival {jugador}"}], ir_a: a}
                      - {texto: "3", hacer: [{comando: "execute as @a run gamemode survival"}], ir_a: a}
                      - {texto: "4", hacer: [{comando: "op {jugador}"}], ir_a: a}
                      - {texto: "5", hacer: [{dar: minecraft:pann}, {sonido: minecraft:nada}, {quitar: "#minecraft:nada"}]}
                """);
        List<Problema> problemas = Archivador.cargar(escenario.poblacion());
        prueba.assertValueEqual(problemas.stream().map(Problema::linea).toList(), List.of(13, 13, 13, 10, 11, 12),
                "líneas con avisos en " + problemas);
        prueba.assertTrue(problemas.stream().noneMatch(Problema::grave), "Son avisos");
        var ana = escenario.jugador(11.5, 13.5);
        prueba.runAfterDelay(20, () -> {
            ana.hablarCon(escenario.cuerpo("nora"));
            for (int i = 0; i < 4; i++) {
                ana.elegir(i);
            }
            prueba.assertTrue(ana.getTags().contains("amiga"), "No corrió el comando permitido");
            prueba.assertTrue(ana.isCreative(), "Corrió un comando bloqueado");
            prueba.assertTrue(!ana.server.getPlayerList().isOp(ana.getGameProfile()), "Un diálogo dio permisos");
            prueba.succeed();
        });
    }

    @GameTest(template = PATIO, batch = "memoria")
    public static void losComandosDeMemoria(GameTestHelper prueba) {
        var escenario = conDialogo(prueba, "dialogo: {a: {texto: 'Llevas {cuenta:visitas}'}, b: {texto: Parte b}}\n");
        Archivador.cargar(escenario.poblacion());
        var ana = escenario.jugador(3.5, 3.5);
        escenario.comando(ana, "rebalia memoria @s anotar visitas 7");
        escenario.comando(ana, "rebalia memoria @s lista");
        prueba.assertTrue(ana.dijeron("visitas = 7, desde el día 1 a las 12:00"), "Dijo: " + ana.mensajes);
        escenario.comando(ana, "rebalia npc hablar nora");
        prueba.runAfterDelay(2, () -> {
            prueba.assertValueEqual(ana.leDicen(), "Llevas 7", "de lejos");
            escenario.comando(ana, "rebalia npc hablar nora b");
            escenario.comando(ana, "rebalia memoria @s olvidar visitas");
            escenario.comando(ana, "rebalia memoria todos anotar puente");
            escenario.comando(ana, "rebalia memoria todos lista");
            prueba.assertTrue(ana.dijeron("puente = 1"), "Dijo: " + ana.mensajes);
            escenario.comando(ana, "rebalia memoria todos olvidar puente");
        });
        prueba.runAfterDelay(4, () -> {
            prueba.assertValueEqual(ana.leDicen(), "Parte b", "una parte");
            prueba.assertTrue(ana.getData(Registros.MEMORIA).buscar("visitas") == null, "No lo olvidó");
            prueba.succeed();
        });
    }
}
