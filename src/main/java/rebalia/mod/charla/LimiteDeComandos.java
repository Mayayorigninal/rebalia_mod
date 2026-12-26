package rebalia.mod.charla;

import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.context.CommandContextBuilder;
import com.mojang.logging.LogUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import rebalia.mod.Ajustes;

/** Los comandos que un diálogo ejecuta por el servidor, y los que no puede. */
final class LimiteDeComandos {
    private static final Logger REGISTRO = LogUtils.getLogger();

    private LimiteDeComandos() {
    }

    /** Como un bloque de comandos: nada que pida ser operador de nivel 3, como /op, /ban o /stop. */
    private static ParseResults<CommandSourceStack> leer(MinecraftServer servidor, CommandSourceStack quien, String comando) {
        return servidor.getCommands().getDispatcher().parse(comando,
                quien.withPermission(Commands.LEVEL_GAMEMASTERS).withSuppressedOutput());
    }

    static void ejecutar(ServerPlayer jugador, String comando, String origen) {
        var leido = leer(jugador.server, jugador.createCommandSourceStack(), comando);
        String problema = problema(leido);
        if (problema != null) {
            REGISTRO.warn("No se pudo ejecutar un comando ({}), «{}»: {}", origen, comando, problema);
            return;
        }
        jugador.server.getCommands().performCommand(leido, comando);
    }

    /** Lo que está mal en ese comando, o null. Los huecos se llenan con alguien inventado. */
    static String revisar(MinecraftServer servidor, String comando) {
        String lleno = comando.replace("{jugador}", "Alguien").replace("{npc}", "alguien").replaceAll("\\{cuenta:[^}]*}+", "1");
        return problema(leer(servidor, servidor.createCommandSourceStack(), lleno));
    }

    private static String problema(ParseResults<CommandSourceStack> leido) {
        // Los de adentro también cuentan: «execute as @a run gamemode creative».
        for (CommandContextBuilder<CommandSourceStack> parte = leido.getContext(); parte != null; parte = parte.getChild()) {
            if (parte.getRootNode() == leido.getContext().getRootNode() && !parte.getNodes().isEmpty()) {
                String nombre = parte.getNodes().getFirst().getNode().getName();
                String corto = nombre.substring(nombre.indexOf(':') + 1);
                if (Ajustes.COMANDOS_BLOQUEADOS.get().contains(corto)) {
                    return "«" + corto + "» está en «comandos_bloqueados», en ajustes.toml";
                }
            }
        }
        var error = Commands.getParseException(leido);
        return error == null ? null : error.getMessage();
    }
}
