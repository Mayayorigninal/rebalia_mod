package rebalia.mod.comandos;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.IOException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import rebalia.mod.muestra.Muestra;
import rebalia.mod.poblacion.Archivador;

/** «/rebalia prueba»: un pueblo inventado para probar el mod en un mundo plano. */
final class ComandoPrueba {
    private static final String CUANTOS = "habitantes";

    private ComandoPrueba() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> crear() {
        return Commands.literal("prueba").requires(Comandos::administra)
                .then(Commands.literal("poblado")
                        .then(Commands.argument(CUANTOS, IntegerArgumentType.integer(1, Muestra.MAXIMO))
                                .executes(ComandoPrueba::avisar)
                                .then(Commands.literal("confirmar").executes(ComandoPrueba::construir))))
                .then(Commands.literal("quitar").executes(ComandoPrueba::quitar));
    }

    private static int avisar(CommandContext<CommandSourceStack> contexto) {
        int lado = Muestra.RADIO * 2 + 1;
        Comandos.decir(contexto.getSource(), Component.literal("Esto reemplaza todo lo que haya en " + lado + "×" + lado
                + " bloques alrededor de ti por un pueblo de prueba, y no se puede deshacer. Úsalo en un mundo de prueba. "
                + "Para seguir, escribe lo mismo con «confirmar» al final.").withStyle(ChatFormatting.YELLOW));
        return 0;
    }

    private static int construir(CommandContext<CommandSourceStack> contexto) throws CommandSyntaxException {
        CommandSourceStack quien = contexto.getSource();
        try {
            Muestra.crear(quien.getLevel(), BlockPos.containing(quien.getPosition()),
                    IntegerArgumentType.getInteger(contexto, CUANTOS), Archivador.carpeta());
        } catch (IOException error) {
            throw Comandos.ERROR.create("No se pudieron escribir los archivos: " + error.getMessage());
        }
        return Comandos.recargar(quien);
    }

    private static int quitar(CommandContext<CommandSourceStack> contexto) throws CommandSyntaxException {
        try {
            Muestra.borrarArchivos(Archivador.carpeta());
        } catch (IOException error) {
            throw Comandos.ERROR.create("No se pudieron borrar los archivos: " + error.getMessage());
        }
        return Comandos.recargar(contexto.getSource());
    }
}
