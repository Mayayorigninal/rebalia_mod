package rebalia.mod.comandos;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import rebalia.mod.Registros;
import rebalia.mod.celular.Celular;

/** «/rebalia celular» da un celular, o lo prende si ya se tiene uno. */
final class ComandoCelular {
    private ComandoCelular() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> crear() {
        return Commands.literal("celular").requires(ComandoEditar::puede).executes(contexto -> dar(contexto.getSource()));
    }

    private static int dar(CommandSourceStack quien) throws CommandSyntaxException {
        ServerPlayer jugador = quien.getPlayerOrException();
        if (jugador.getInventory().contains(objeto -> objeto.is(Registros.CELULAR.get()))) {
            Celular.abrir(jugador);
            return 1;
        }
        if (!jugador.getInventory().add(Registros.CELULAR.toStack())) {
            throw Comandos.ERROR.create("No te cabe nada más. Deja un lugar libre en tu inventario");
        }
        Comandos.decir(quien, "Aquí está tu celular. Tómalo en la mano y haz clic derecho para prenderlo");
        return 1;
    }
}
