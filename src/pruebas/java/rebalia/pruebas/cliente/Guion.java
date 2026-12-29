package rebalia.pruebas.cliente;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import rebalia.mod.RebaliaMod;
import rebalia.pruebas.Banco;

/**
 * Maneja el juego solo, siguiendo un archivo: ./gradlew runClient -Pguion=herramientas/guiones/pueblo.txt
 *
 * <p>Cada línea es un paso: «esperar 100» ticks, «comando time set noon», «opcion fov 70», «foto nombre»,
 * «tecla 1», «tecla enter», «tecla esc», «clic Guardar», «escribir Marta» o «rueda 200,100 -3» en la ventana abierta, «cuadros nombre 200» para medir cuánto tarda cada cuadro,
 * «galeria» para poner a un NPC con cada gesto, «platica» para dos que charlan, «combate» para unos guardias, y «fin».
 *
 * <p>Con -Pservidor=localhost entra a ese servidor en vez de crear un mundo. Antes hay que darle permiso: «op Dev».
 */
@EventBusSubscriber(modid = Banco.MOD, value = Dist.CLIENT)
public final class Guion {
    private static final Logger REGISTRO = LogUtils.getLogger();
    private static final String ARCHIVO = System.getProperty("rebalia.guion");
    private static final String SERVIDOR = System.getProperty("rebalia.servidor");

    private static Deque<String> pasos;
    private static int espera = 40;
    private static String midiendo;
    private static int cuadros;
    private static int total;
    private static long suma;
    private static long ultimo;

    private Guion() {
    }

    @SubscribeEvent
    static void enCadaTick(ClientTickEvent.Post evento) throws IOException {
        Minecraft juego = Minecraft.getInstance();
        if (ARCHIVO == null || juego.getOverlay() != null) {
            return;
        }
        if (pasos == null) {
            pasos = new ArrayDeque<>(Files.readAllLines(Path.of(ARCHIVO)));
            if (SERVIDOR == null) {
                crearMundo(juego);
            } else {
                ConnectScreen.startConnecting(juego.screen, juego, ServerAddress.parseString(SERVIDOR),
                        new ServerData("guion", SERVIDOR, ServerData.Type.OTHER), false, null);
            }
            return;
        }
        if (juego.level == null || juego.player == null) {
            return;
        }
        Galeria.posar();
        if (--espera > 0 || midiendo != null) {
            return;
        }
        if (juego.screen != null && !juego.screen.getClass().getName().matches("(rebalia|dev\\.diorama)\\..*")) {
            juego.setScreen(null);
        }
        String linea = pasos.isEmpty() ? "fin" : pasos.remove().strip();
        if (!linea.isEmpty() && !linea.startsWith("#")) {
            hacer(juego, linea);
        }
    }

    private static void hacer(Minecraft juego, String linea) throws IOException {
        String[] partes = linea.split(" ", 2);
        String resto = partes.length > 1 ? partes[1] : "";
        switch (partes[0]) {
            case "esperar" -> espera = Integer.parseInt(resto);
            case "comando" -> {
                var servidor = juego.getSingleplayerServer();
                if (servidor == null) {
                    juego.player.connection.sendCommand(resto);
                    return;
                }
                servidor.execute(() -> servidor.getCommands().performPrefixedCommand(
                        servidor.getPlayerList().getPlayers().getFirst().createCommandSourceStack().withPermission(4), resto));
            }
            case "tecla" -> {
                if (juego.screen != null) {
                    int tecla = switch (resto) {
                        case "enter" -> GLFW.GLFW_KEY_ENTER;
                        case "esc" -> GLFW.GLFW_KEY_ESCAPE;
                        case "tab" -> GLFW.GLFW_KEY_TAB;
                        default -> resto.charAt(0);
                    };
                    juego.screen.keyPressed(tecla, 0, 0);
                }
            }
            // Clic derecho en lo que se está mirando.
            case "usar" -> KeyMapping.click(juego.options.keyUse.getKey());
            // Deja el ratón ahí sin hacer clic, para ver un aviso: «raton 320,140».
            case "raton" -> Raton.dejar(juego, resto);
            case "clic" -> Raton.clic(juego, resto);
            case "escribir" -> Raton.escribir(juego.screen, resto);
            case "rueda" -> Raton.rueda(juego.screen, resto);
            case "opcion" -> {
                String[] opcion = resto.split(" ");
                int valor = Integer.parseInt(opcion[1]);
                switch (opcion[0]) {
                    case "fov" -> juego.options.fov().set(valor);
                    case "distancia" -> juego.options.renderDistance().set(valor);
                    case "interfaz" -> juego.options.hideGui = valor == 0;
                    case "escala" -> {
                        juego.options.guiScale().set(valor);
                        juego.resizeDisplay();
                    }
                    default -> throw new IllegalArgumentException(linea);
                }
            }
            case "ajuste" -> {
                // De dibujo.toml, como «ajuste npcs.codos 0».
                String[] ajuste = resto.split(" ");
                var hoja = (ModConfigSpec) ModConfigs.getModConfigs(RebaliaMod.ID).stream()
                        .filter(una -> una.getType() == ModConfig.Type.CLIENT).findFirst().orElseThrow().getSpec();
                hoja.getValues().<ModConfigSpec.IntValue>get(ajuste[0]).set(Integer.parseInt(ajuste[1]));
            }
            case "foto" -> Screenshot.grab(juego.gameDirectory, resto + ".png", juego.getMainRenderTarget(),
                    aviso -> REGISTRO.info("GUION foto {}", resto));
            case "cuadros" -> {
                String[] datos = resto.split(" ");
                total = Integer.parseInt(datos[1]);
                cuadros = -10;
                suma = 0;
                midiendo = datos[0];
            }
            case "galeria" -> Galeria.escribir();
            case "oficios" -> Galeria.oficios();
            case "platica" -> Galeria.platica();
            case "combate" -> Galeria.combate();
            case "dibujos" -> Dibujos.escribir(juego.gameDirectory.toPath().resolve("dibujos"));
            case "soltar" -> juego.screen.onFilesDrop(List.of(juego.gameDirectory.toPath().resolve("dibujos").resolve(resto)));
            case "fin" -> juego.stop();
            default -> throw new IllegalArgumentException(linea);
        }
    }

    @SubscribeEvent
    static void antesDelCuadro(RenderFrameEvent.Pre evento) {
        long ahora = System.nanoTime();
        if (midiendo != null && ++cuadros > 0) {
            suma += ahora - ultimo;
            if (cuadros == total) {
                REGISTRO.info("GUION cuadros {}: {} ms, {}", midiendo, String.format(Locale.ROOT, "%.2f", suma / 1e6 / total),
                        Minecraft.getInstance().levelRenderer.getEntityStatistics());
                midiendo = null;
            }
        }
        ultimo = ahora;
    }

    private static void crearMundo(Minecraft juego) {
        juego.options.pauseOnLostFocus = false;
        juego.options.tutorialStep = TutorialSteps.NONE;
        juego.options.framerateLimit().set(260);
        juego.options.enableVsync().set(false);
        var ajustes = new LevelSettings("guion", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(),
                WorldDataConfiguration.DEFAULT);
        juego.createWorldOpenFlows().createFreshLevel("guion", ajustes, new WorldOptions(1, false, false),
                registros -> registros.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                        .value().createWorldDimensions(), juego.screen);
    }
}
