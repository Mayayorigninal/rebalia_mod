package rebalia.mod.comandos;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import rebalia.mod.RebaliaMod;

/** «/rebalia responder»: lo que escribe un clic en una opción del chat. Solo vale para la pregunta abierta de ese jugador. */
final class ComandoResponder {
    private ComandoResponder() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> crear() {
        return Commands.literal("responder")
                .then(Commands.argument("turno", IntegerArgumentType.integer(0))
                        .then(Commands.argument("opcion", IntegerArgumentType.integer(0)).executes(contexto -> {
                            var jugador = contexto.getSource().getPlayerOrException();
                            boolean vale = RebaliaMod.charlas() != null && RebaliaMod.charlas().contestar(jugador,
                                    IntegerArgumentType.getInteger(contexto, "turno"),
                                    IntegerArgumentType.getInteger(contexto, "opcion"));
                            if (!vale) {
                                jugador.displayClientMessage(Component.literal("Esa pregunta ya pasó")
                                        .withStyle(ChatFormatting.GRAY), true);
                            }
                            return vale ? 1 : 0;
                        })));
    }
}
