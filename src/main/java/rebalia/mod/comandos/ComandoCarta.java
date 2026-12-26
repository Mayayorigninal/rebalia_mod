package rebalia.mod.comandos;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import rebalia.mod.charla.Cartero;

/** «/rebalia cartas» las enseña a cualquiera; «/rebalia carta» manda una, también como premio de FTB Quests. */
final class ComandoCarta {
    private static final String JUGADOR = "jugador";
    private static final String CARTA = "carta";
    private static final String DIAS = "dias";

    private ComandoCarta() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> leer() {
        return Commands.literal("cartas").executes(contexto -> {
            Comandos.poblacion();
            Cartero.abrir(contexto.getSource().getPlayerOrException());
            return 1;
        });
    }

    static LiteralArgumentBuilder<CommandSourceStack> crear() {
        return Commands.literal("carta").requires(Comandos::administra)
                .then(Commands.argument(JUGADOR, EntityArgument.player()).then(Commands.argument(CARTA, StringArgumentType.string())
                        .suggests((contexto, opciones) -> SharedSuggestionProvider.suggest(Comandos.poblacion().datos().cartas().keySet()
                                .stream().map(StringArgumentType::escapeIfRequired), opciones))
                        .executes(contexto -> enviar(contexto, 0))
                        .then(Commands.argument(DIAS, IntegerArgumentType.integer(0, 365)).executes(contexto ->
                                enviar(contexto, IntegerArgumentType.getInteger(contexto, DIAS))))));
    }

    private static int enviar(CommandContext<CommandSourceStack> contexto, int dias) throws CommandSyntaxException {
        Comandos.poblacion();
        var jugador = EntityArgument.getPlayer(contexto, JUGADOR);
        String motivo = Cartero.enviar(jugador, StringArgumentType.getString(contexto, CARTA), "", dias);
        if (motivo != null) {
            throw Comandos.ERROR.create(motivo);
        }
        Comandos.decir(contexto.getSource(), "Mandada a " + jugador.getGameProfile().getName()
                + (dias == 0 ? "" : dias == 1 ? ". Le llega mañana" : ". Le llega en " + dias + " días"));
        return 1;
    }
}
