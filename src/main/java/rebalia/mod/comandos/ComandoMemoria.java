package rebalia.mod.comandos;

import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import rebalia.mod.Registros;
import rebalia.mod.charla.MemoriaGuardada;
import rebalia.mod.datos.Hora;
import rebalia.mod.dialogo.Memoria;

/** «/rebalia memoria»: ver y cambiar lo que los NPCs recuerdan. Otros mods también lo usan, por ejemplo al dar un premio. */
final class ComandoMemoria {
    private static final String CLAVE = "clave";
    private static final String VALOR = "valor";

    @FunctionalInterface
    private interface DeQuien {
        Memoria en(CommandContext<CommandSourceStack> contexto) throws CommandSyntaxException;
    }

    private ComandoMemoria() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> crear() {
        return Commands.literal("memoria").requires(Comandos::administra)
                .then(ordenes(Commands.literal("todos"),
                        contexto -> MemoriaGuardada.deTodos(contexto.getSource().getServer())))
                .then(ordenes(Commands.argument("jugador", EntityArgument.player()),
                        contexto -> EntityArgument.getPlayer(contexto, "jugador").getData(Registros.MEMORIA)));
    }

    private static <T extends ArgumentBuilder<CommandSourceStack, T>> T ordenes(T rama, DeQuien deQuien) {
        return rama
                .then(Commands.literal("lista").executes(contexto -> lista(contexto.getSource(), deQuien.en(contexto))))
                .then(Commands.literal("anotar").then(clave(deQuien)
                        .executes(contexto -> anotar(contexto, deQuien.en(contexto), 1))
                        .then(Commands.argument(VALOR, LongArgumentType.longArg()).executes(contexto ->
                                anotar(contexto, deQuien.en(contexto), LongArgumentType.getLong(contexto, VALOR))))))
                .then(Commands.literal("olvidar").then(clave(deQuien)
                        .executes(contexto -> olvidar(contexto, deQuien.en(contexto)))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> clave(DeQuien deQuien) {
        // Entre comillas acepta acentos, igual que los archivos.
        return Commands.argument(CLAVE, StringArgumentType.string()).suggests((contexto, opciones) ->
                SharedSuggestionProvider.suggest(deQuien.en(contexto).todo().keySet().stream()
                        .map(StringArgumentType::escapeIfRequired), opciones));
    }

    private static int lista(CommandSourceStack quien, Memoria memoria) {
        if (memoria.todo().isEmpty()) {
            Comandos.decir(quien, "Todavía no hay nada anotado");
        }
        memoria.todo().forEach((clave, recuerdo) -> Comandos.decir(quien, Component.literal(clave).withStyle(ChatFormatting.GOLD)
                .append(Component.literal(" = " + recuerdo.valor() + ", desde el día "
                        + (recuerdo.cuando().hora() / Hora.DIA + 1) + " a las " + Hora.deTicks(recuerdo.cuando().hora()))
                        .withStyle(ChatFormatting.WHITE))));
        return memoria.todo().size();
    }

    private static int anotar(CommandContext<CommandSourceStack> contexto, Memoria memoria, long valor) {
        String clave = StringArgumentType.getString(contexto, CLAVE);
        memoria.anotar(clave, valor, MemoriaGuardada.ahora(contexto.getSource().getServer()));
        Comandos.decir(contexto.getSource(), "Anotado: " + clave + " = " + valor);
        return 1;
    }

    private static int olvidar(CommandContext<CommandSourceStack> contexto, Memoria memoria) {
        String clave = StringArgumentType.getString(contexto, CLAVE);
        boolean estaba = memoria.olvidar(clave);
        Comandos.decir(contexto.getSource(), estaba ? "Olvidado: " + clave : "No había nada anotado como «" + clave + "»");
        return estaba ? 1 : 0;
    }
}
