package rebalia.pruebas;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import rebalia.mod.RebaliaMod;

/** «/banco»: mete jugadores falsos y mide cuánto tarda cada tick del servidor completo. */
@EventBusSubscriber(modid = Banco.MOD)
public final class Banco {
    /** Las pruebas son un mod aparte. */
    public static final String MOD = "rebalia_pruebas";

    private static final Logger REGISTRO = LogUtils.getLogger();
    private static final List<JugadorFalso> JUGADORES = new ArrayList<>();

    private static long[] ticks;
    private static int medidos;
    private static long comienzo;
    private static String nombre;
    private static Vigilante vigilante;
    private static BancoDeDinero dinero;
    private static BancoDeCharlas charlas;
    private static BancoDeVideo video;
    private static boolean contestan;

    private Banco() {
    }

    @SubscribeEvent
    static void comandos(RegisterCommandsEvent evento) {
        evento.getDispatcher().register(Commands.literal("banco").requires(quien -> quien.hasPermission(4))
                .then(Commands.literal("jugadores").then(Commands.argument("cuantos", IntegerArgumentType.integer(0, 100))
                        .executes(c -> jugadores(c.getSource(), IntegerArgumentType.getInteger(c, "cuantos")))))
                .then(Commands.literal("aldeanos").then(Commands.argument("cuantos", IntegerArgumentType.integer(0, 1000))
                        .executes(c -> aldeanos(c.getSource(), IntegerArgumentType.getInteger(c, "cuantos")))))
                .then(Commands.literal("bloques").then(Commands.argument("lugar", BlockPosArgument.blockPos())
                        .executes(c -> bloques(c.getSource(), BlockPosArgument.getBlockPos(c, "lugar")))))
                .then(Commands.literal("hablar").then(Commands.argument("npc", StringArgumentType.word())
                        .executes(c -> hablar(c.getSource(), StringArgumentType.getString(c, "npc"), 0))
                        .then(Commands.argument("jugador", IntegerArgumentType.integer(0)).executes(c -> hablar(c.getSource(),
                                StringArgumentType.getString(c, "npc"), IntegerArgumentType.getInteger(c, "jugador"))))))
                .then(Commands.literal("elegir").then(Commands.argument("jugador", IntegerArgumentType.integer(0))
                        .then(Commands.argument("opcion", IntegerArgumentType.integer(0)).executes(c -> elegir(c.getSource(),
                                IntegerArgumentType.getInteger(c, "jugador"), IntegerArgumentType.getInteger(c, "opcion"))))))
                .then(Commands.literal("como").then(Commands.argument("jugador", IntegerArgumentType.integer(0))
                        .then(Commands.argument("comando", StringArgumentType.greedyString()).executes(c -> como(c.getSource(),
                                IntegerArgumentType.getInteger(c, "jugador"), StringArgumentType.getString(c, "comando"))))))
                .then(Commands.literal("cajero").then(Commands.argument("lugar", BlockPosArgument.blockPos())
                        .executes(c -> cajero(c.getSource(), BlockPosArgument.getLoadedBlockPos(c, "lugar")))))
                .then(Commands.literal("dinero").executes(c -> dinero(c.getSource()))
                        .then(Commands.literal("contar").executes(c -> contar(c.getSource()))))
                .then(Commands.literal("charlas").executes(c -> {
                    charlas = new BancoDeCharlas();
                    return 1;
                }))
                .then(Commands.literal("video").executes(c -> video(c.getSource(), 0, 0))
                        .then(Commands.argument("personas", IntegerArgumentType.integer(2, 8))
                        .then(Commands.argument("kb", IntegerArgumentType.integer(0, 150)).executes(c -> video(c.getSource(),
                                IntegerArgumentType.getInteger(c, "personas"), IntegerArgumentType.getInteger(c, "kb"))))))
                .then(Commands.literal("contesta").executes(c -> {
                    JUGADORES.forEach(uno -> uno.getInventory().add(rebalia.mod.Registros.CELULAR.toStack()));
                    contestan = true;
                    return 1;
                }))
                .then(Commands.literal("vigilar").executes(c -> vigilar(c.getSource())))
                .then(Commands.literal("medir").then(Commands.argument("ticks", IntegerArgumentType.integer(1))
                        .then(Commands.argument("nombre", StringArgumentType.word()).executes(c -> medir(c.getSource(),
                                IntegerArgumentType.getInteger(c, "ticks"), StringArgumentType.getString(c, "nombre")))))));
    }

    /** La mitad se queda parada en la plaza y la otra mitad camina por las calles. */
    private static int jugadores(CommandSourceStack quien, int cuantos) {
        JUGADORES.forEach(JugadorFalso::desconectar);
        JUGADORES.clear();
        Vec3 centro = quien.getPosition();
        for (int i = 0; i < cuantos; i++) {
            double angulo = i * 2.4;
            var jugador = JugadorFalso.conectar(quien.getLevel(), "Falso" + i,
                    centro.x + Math.cos(angulo) * 8.5, centro.y, centro.z + Math.sin(angulo) * 8.5);
            if (i % 2 == 1) {
                double lado = 7 + 14 * (i / 2 % 3);
                jugador.recorrer(new double[][] {{centro.x - lado, centro.z - lado}, {centro.x + lado, centro.z - lado},
                    {centro.x + lado, centro.z + lado}, {centro.x - lado, centro.z + lado}});
            }
            JUGADORES.add(jugador);
        }
        return cuantos;
    }

    /** Un jugador falso va con ese NPC, le hace clic y se anota qué le contesta. */
    private static int hablar(CommandSourceStack quien, String id, int cual) {
        var jugador = JUGADORES.get(cual);
        var npc = RebaliaMod.poblacion().vecino(id).cuerpo();
        if (npc == null) {
            quien.sendFailure(Component.literal(id + " no tiene cuerpo: acerca antes al jugador"));
            return 0;
        }
        jugador.mensajes.clear();
        jugador.ventana = null;
        jugador.llevar(npc.getX() + 1, npc.getY(), npc.getZ());
        jugador.hablarCon(npc);
        return contar(quien, jugador);
    }

    /** Hay comandos que solo aceptan a un jugador, y con «/execute as» no se dejan. */
    private static int como(CommandSourceStack quien, int cual, String comando) {
        var jugador = JUGADORES.get(cual);
        jugador.mensajes.clear();
        quien.getServer().getCommands().performPrefixedCommand(jugador.createCommandSourceStack(), comando);
        quien.sendSuccess(() -> Component.literal("Mensajes: " + jugador.mensajes), false);
        return 1;
    }

    /** Ese jugador falso contesta. Las opciones se cuentan desde 0. */
    private static int elegir(CommandSourceStack quien, int cual, int opcion) {
        var jugador = JUGADORES.get(cual);
        jugador.mensajes.clear();
        jugador.elegir(opcion);
        return contar(quien, jugador);
    }

    private static int contar(CommandSourceStack quien, JugadorFalso jugador) {
        String opciones = jugador.ventana == null ? "" : jugador.ventana.opciones().stream()
                .map(una -> una.texto().getString() + (una.motivo().isPresent() ? " (no puede)" : "")).toList().toString();
        quien.sendSuccess(() -> Component.literal("Le dice: " + jugador.leDicen() + ". Opciones: " + opciones + ". Mensajes: "
                + jugador.mensajes), false);
        return jugador.ventana == null ? 0 : 1;
    }

    /** El primer jugador falso va a ese cajero, le hace clic y se anota si se abrió. */
    private static int cajero(CommandSourceStack quien, BlockPos lugar) {
        var jugador = JUGADORES.getFirst();
        jugador.mensajes.clear();
        jugador.cajero = null;
        jugador.llevar(lugar.getX() + 0.5, lugar.getY(), lugar.getZ() + 1.5);
        jugador.tocar(lugar);
        quien.sendSuccess(() -> Component.literal((jugador.cajero == null ? "No se abrió" : "Se abrió") + ". Mensajes: "
                + jugador.mensajes), false);
        return jugador.cajero == null ? 0 : 1;
    }

    private static int aldeanos(CommandSourceStack quien, int cuantos) {
        ServerLevel nivel = quien.getLevel();
        nivel.getEntities(EntityType.VILLAGER, aldeano -> true).forEach(aldeano -> aldeano.discard());
        RandomSource azar = RandomSource.create(3);
        for (int i = 0; i < cuantos; i++) {
            // En las esquinas de las calles, que siempre están libres.
            var lugar = BlockPos.containing(quien.getPosition())
                    .offset(azar.nextInt(8) * 14 - 49, 0, azar.nextInt(8) * 14 - 49);
            EntityType.VILLAGER.spawn(nivel, lugar, MobSpawnType.COMMAND);
        }
        return cuantos;
    }

    /** Lo que hay en 5×5 bloques, a la altura de los pies y de la cabeza. */
    private static int bloques(CommandSourceStack quien, BlockPos centro) {
        for (int y = 0; y < 2; y++) {
            for (int z = -2; z <= 2; z++) {
                StringBuilder fila = new StringBuilder("y+" + y + " z" + (z < 0 ? "" : "+") + z + ": ");
                for (int x = -2; x <= 2; x++) {
                    var bloque = quien.getLevel().getBlockState(centro.offset(x, y, z)).getBlock();
                    fila.append(BuiltInRegistries.BLOCK.getKey(bloque).getPath()).append("  ");
                }
                quien.sendSuccess(() -> Component.literal(fila.toString()), false);
            }
        }
        return 1;
    }

    private static int medir(CommandSourceStack quien, int cuantos, String como) {
        ticks = new long[cuantos];
        medidos = 0;
        nombre = como;
        quien.sendSuccess(() -> Component.literal("Midiendo " + cuantos + " ticks"), false);
        return cuantos;
    }

    /** La primera vez empieza a vigilar; la segunda dice qué vio. */
    private static int vigilar(CommandSourceStack quien) {
        String texto = vigilante == null ? "Vigilando" : vigilante.resumen();
        vigilante = vigilante == null ? new Vigilante() : null;
        quien.sendSuccess(() -> Component.literal(texto), false);
        return 1;
    }

    /** La primera vez empiezan a mover dinero; la segunda se detienen. */
    private static int dinero(CommandSourceStack quien) {
        String texto = dinero == null ? "Moviendo dinero" : "Hicieron " + dinero.hechos() + " cosas";
        dinero = dinero == null ? new BancoDeDinero() : null;
        quien.sendSuccess(() -> Component.literal(texto), false);
        return 1;
    }

    /** Los primeros jugadores falsos se llaman, con cuadros de ese peso o en ligero si es 0. Sin números, cuelgan. */
    private static int video(CommandSourceStack quien, int personas, int kb) {
        String texto = video == null ? "Nadie hablaba" : video.resumen();
        video = personas == 0 ? null : new BancoDeVideo(JUGADORES.subList(0, personas), kb);
        quien.sendSuccess(() -> Component.literal(texto), false);
        return 1;
    }

    private static int contar(CommandSourceStack quien) {
        long total = BancoDeDinero.total(JUGADORES);
        quien.sendSuccess(() -> Component.literal("TOTAL " + total + " entre " + JUGADORES.size()
                + ", hechos " + (dinero == null ? 0 : dinero.hechos())), false);
        return 1;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void antes(ServerTickEvent.Pre evento) {
        comienzo = System.nanoTime();
        if (video != null) {
            video.tick();
        }
        if (contestan) {
            BancoDeVideo.contestar(JUGADORES);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void despues(ServerTickEvent.Post evento) {
        long tardo = System.nanoTime() - comienzo;
        if (vigilante != null) {
            vigilante.revisar(RebaliaMod.poblacion());
        }
        if (dinero != null) {
            dinero.tick(JUGADORES);
        }
        if (charlas != null && !charlas.tick(JUGADORES.getFirst())) {
            REGISTRO.info(charlas.resumen());
            charlas = null;
        }
        if (ticks == null) {
            return;
        }
        ticks[medidos++] = tardo;
        if (medidos == ticks.length) {
            guardar();
            ticks = null;
        }
    }

    private static void guardar() {
        long[] orden = ticks.clone();
        Arrays.sort(orden);
        String resumen = String.format(Locale.ROOT, "%s;%d;%.3f;%.3f;%.3f;%.3f;%.3f", nombre, orden.length,
                Arrays.stream(orden).average().orElse(0) / 1e6, orden[orden.length / 2] / 1e6,
                orden[(int) (orden.length * 0.95)] / 1e6, orden[(int) (orden.length * 0.99)] / 1e6,
                orden[orden.length - 1] / 1e6);
        int peor = 0;
        for (int i = 1; i < ticks.length; i++) {
            peor = ticks[i] > ticks[peor] ? i : peor;
        }
        REGISTRO.info("BANCO nombre;ticks;promedio;mediana;p95;p99;peor (ms) {} (el peor fue el tick {})", resumen, peor);
        StringBuilder porHora = new StringBuilder(resumen).append('\n');
        // El promedio de cada mil ticks, para ver qué hora del día pesa más.
        for (int i = 0; i < ticks.length; i += 1000) {
            double promedio = Arrays.stream(ticks, i, Math.min(ticks.length, i + 1000)).average().orElse(0) / 1e6;
            porHora.append(String.format(Locale.ROOT, "%d;%.3f%n", i, promedio));
        }
        try {
            Files.createDirectories(Path.of("banco"));
            Files.writeString(Path.of("banco", nombre + ".csv"), porHora);
        } catch (IOException error) {
            REGISTRO.error("No se pudo guardar la medición", error);
        }
    }
}
