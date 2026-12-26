package rebalia.mod.editor;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.server.permission.PermissionAPI;
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import net.neoforged.neoforge.server.permission.nodes.PermissionTypes;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;

/**
 * Quién puede cambiar a los NPCs desde el juego: quien administra el servidor, quien esté en la lista de los ajustes y
 * quien tenga el permiso «rebalia_mod.editar» en un mod de permisos.
 */
public final class Editores {
    private static final PermissionNode<Boolean> EDITAR = new PermissionNode<>(RebaliaMod.ID, "editar", PermissionTypes.BOOLEAN,
            (jugador, id, contexto) -> jugador != null && (jugador.hasPermissions(Commands.LEVEL_GAMEMASTERS)
                    || estaEnLaLista(jugador.getGameProfile().getName())));

    private Editores() {
    }

    public static void registrar(PermissionGatherEvent.Nodes evento) {
        evento.addNodes(EDITAR);
    }

    public static boolean puede(ServerPlayer jugador) {
        return PermissionAPI.getPermission(jugador, EDITAR);
    }

    public static List<String> lista() {
        return List.copyOf(Ajustes.EDITORES.get());
    }

    private static boolean estaEnLaLista(String nombre) {
        return Ajustes.EDITORES.get().stream().anyMatch(nombre::equalsIgnoreCase);
    }

    /** Lo agrega o lo quita de la lista. Devuelve false si ya estaba así. */
    public static boolean permitir(MinecraftServer servidor, String nombre, boolean puede) {
        if (estaEnLaLista(nombre) == puede) {
            return false;
        }
        List<String> nueva = new ArrayList<>(lista());
        if (puede) {
            nueva.add(nombre);
        } else {
            nueva.removeIf(nombre::equalsIgnoreCase);
        }
        Ajustes.EDITORES.set(nueva);
        Ajustes.EDITORES.save();
        ServerPlayer jugador = servidor.getPlayerList().getPlayerByName(nombre);
        if (jugador != null) {
            // Para que el comando le aparezca, o deje de aparecerle, sin volver a entrar.
            servidor.getCommands().sendCommands(jugador);
        }
        return true;
    }
}
