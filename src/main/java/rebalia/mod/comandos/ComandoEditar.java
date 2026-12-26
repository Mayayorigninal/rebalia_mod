package rebalia.mod.comandos;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import rebalia.mod.editor.Editores;
import rebalia.mod.editor.Mesa;

/** «/rebalia editar» abre la ventana para crear y cambiar NPCs; «/rebalia editores» dice quién puede usarla. */
final class ComandoEditar {
    private ComandoEditar() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> crear() {
        return Commands.literal("editar").requires(ComandoEditar::puede)
                .executes(contexto -> abrir(contexto.getSource(), ""))
                .then(ComandoNpc.quien().executes(contexto -> abrir(contexto.getSource(), Comandos.poblacion().datos()
                        .archivoDelNpc(ComandoNpc.vecino(contexto).ficha().id()))));
    }

    static boolean puede(CommandSourceStack quien) {
        return quien.getPlayer() != null && Editores.puede(quien.getPlayer());
    }

    private static int abrir(CommandSourceStack quien, String archivo) throws CommandSyntaxException {
        Mesa.abrir(quien.getPlayerOrException(), archivo);
        return 1;
    }

    static LiteralArgumentBuilder<CommandSourceStack> crearEditores() {
        return Commands.literal("editores").requires(Comandos::administra)
                .executes(contexto -> lista(contexto.getSource()))
                .then(Commands.literal("lista").executes(contexto -> lista(contexto.getSource())))
                .then(Commands.literal("agregar").then(Commands.argument("jugador", StringArgumentType.word())
                        .suggests((contexto, opciones) ->
                                SharedSuggestionProvider.suggest(contexto.getSource().getOnlinePlayerNames(), opciones))
                        .executes(contexto -> permitir(contexto.getSource(), StringArgumentType.getString(contexto, "jugador"), true))))
                .then(Commands.literal("quitar").then(Commands.argument("jugador", StringArgumentType.word())
                        .suggests((contexto, opciones) -> SharedSuggestionProvider.suggest(Editores.lista(), opciones))
                        .executes(contexto -> permitir(contexto.getSource(), StringArgumentType.getString(contexto, "jugador"), false))));
    }

    private static int lista(CommandSourceStack quien) {
        List<String> nombres = Editores.lista();
        Comandos.decir(quien, nombres.isEmpty() ? "Solo quien administra el servidor puede editar NPCs"
                : "Además de quien administra, pueden editar NPCs: " + String.join(", ", nombres));
        return nombres.size();
    }

    private static int permitir(CommandSourceStack quien, String nombre, boolean puede) throws CommandSyntaxException {
        if (!Editores.permitir(quien.getServer(), nombre, puede)) {
            throw Comandos.ERROR.create(nombre + (puede ? " ya estaba en la lista" : " no está en la lista"));
        }
        Comandos.decir(quien, puede ? nombre + " ya puede crear y cambiar NPCs con /rebalia editar"
                : nombre + " ya no puede cambiar NPCs");
        return 1;
    }
}
