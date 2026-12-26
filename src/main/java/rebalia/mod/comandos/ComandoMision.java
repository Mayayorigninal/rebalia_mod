package rebalia.mod.comandos;

import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.stream.Stream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;
import rebalia.mod.Registros;
import rebalia.mod.charla.MemoriaGuardada;
import rebalia.mod.dialogo.Memoria;
import rebalia.mod.dialogo.Menciones;
import rebalia.mod.dialogo.Misiones;
import rebalia.mod.dialogo.Misiones.Estado;
import rebalia.mod.dialogo.RevisionDeDialogos;
import rebalia.mod.dinero.Monedas;
import rebalia.mod.mercado.Dinero;
import rebalia.mod.mercado.PremioDeMision;

/**
 * «/rebalia mision»: ver y cambiar en qué va una misión. Es lo que FTB Quests escribe como premio para que los NPCs se
 * enteren; por eso no le avisa de vuelta, que sería dar vueltas sin fin.
 */
final class ComandoMision {
    private static final String JUGADOR = "jugador";
    private static final String MISION = "mision";
    private static final String CANTIDAD = "cantidad";

    private ComandoMision() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> crear() {
        return Commands.literal("mision").requires(Comandos::administra)
                .then(Commands.literal("ver").then(Commands.argument(JUGADOR, EntityArgument.player()).executes(ComandoMision::ver)))
                .then(Commands.literal("pagar").then(Commands.argument(JUGADOR, EntityArgument.player())
                        .then(Commands.argument(CANTIDAD, LongArgumentType.longArg(1, Monedas.PRECIO_MAXIMO)).then(mision()
                                .executes(contexto -> pagar(contexto, false))
                                .then(Commands.literal("repetible").executes(contexto -> pagar(contexto, true)))))))
                .then(poner("iniciar", Estado.ACTIVA))
                .then(poner("completar", Estado.COMPLETADA))
                .then(poner("reiniciar", Estado.SIN_EMPEZAR));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> poner(String orden, Estado estado) {
        return Commands.literal(orden).then(Commands.argument(JUGADOR, EntityArgument.player())
                .then(mision().executes(contexto -> poner(contexto, estado))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> mision() {
        return Commands.argument(MISION, StringArgumentType.string())
                .suggests((contexto, opciones) -> SharedSuggestionProvider.suggest(conocidas(contexto), opciones));
    }

    /** Las que nombran los diálogos. */
    private static Stream<String> conocidas(CommandContext<CommandSourceStack> contexto) throws CommandSyntaxException {
        return RevisionDeDialogos.escritos(Comandos.poblacion().datos()).stream()
                .flatMap(uno -> uno.menciones().de(Menciones.Tipo.MISION)).map(Menciones.Mencion::nombre).distinct().sorted()
                .map(StringArgumentType::escapeIfRequired);
    }

    private static int poner(CommandContext<CommandSourceStack> contexto, Estado estado) throws CommandSyntaxException {
        ServerPlayer jugador = EntityArgument.getPlayer(contexto, JUGADOR);
        String mision = cual(contexto);
        boolean cambio = Misiones.poner(jugador.getData(Registros.MEMORIA), mision, estado, MemoriaGuardada.ahora(jugador.server));
        Comandos.decir(contexto.getSource(), "«" + mision + "» de " + jugador.getGameProfile().getName()
                + (cambio ? " ahora está " : " ya estaba ") + leer(estado));
        return 1;
    }

    private static int pagar(CommandContext<CommandSourceStack> contexto, boolean repetible) throws CommandSyntaxException {
        ServerPlayer jugador = EntityArgument.getPlayer(contexto, JUGADOR);
        String mision = cual(contexto);
        long pagado = PremioDeMision.pagar(jugador, mision, LongArgumentType.getLong(contexto, CANTIDAD), repetible);
        Comandos.decir(contexto.getSource(), pagado > 0 ? jugador.getGameProfile().getName() + " recibió " + Dinero.texto(pagado)
                : "No se le pagó: " + (repetible ? "hoy ya no le toca más, o está muerto" : "ya había cobrado el premio de «" + mision + "»"));
        return (int) pagado;
    }

    private static String cual(CommandContext<CommandSourceStack> contexto) {
        return Misiones.sinGato(StringArgumentType.getString(contexto, MISION));
    }

    private static int ver(CommandContext<CommandSourceStack> contexto) throws CommandSyntaxException {
        Memoria memoria = EntityArgument.getPlayer(contexto, JUGADOR).getData(Registros.MEMORIA);
        var todas = Misiones.todas(memoria);
        if (todas.isEmpty()) {
            Comandos.decir(contexto.getSource(), "No ha empezado ninguna misión con los NPCs");
        }
        todas.forEach(una -> Comandos.decir(contexto.getSource(), una + ": " + leer(Misiones.estado(memoria, una))
                + (Misiones.yaCobro(memoria, una) ? ", con su premio cobrado" : "")));
        return todas.size();
    }

    private static String leer(Estado estado) {
        return estado.nombre().replace('_', ' ');
    }
}
