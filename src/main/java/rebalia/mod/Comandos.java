package rebalia.mod;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** Todo lo que se escribe después de /rebalia. */
final class Comandos {
    private Comandos() {
    }

    static void registrar(CommandDispatcher<CommandSourceStack> despachador, String version) {
        despachador.register(Commands.literal("rebalia")
                .then(Commands.literal("version").executes(contexto -> {
                    // El texto de respaldo sirve a quien entra sin tener el mod instalado.
                    contexto.getSource().sendSuccess(() -> Component.translatableWithFallback(
                            "rebalia_mod.comando.version", "Rebalia Mod %s", version), false);
                    return 1;
                })));
    }
}
