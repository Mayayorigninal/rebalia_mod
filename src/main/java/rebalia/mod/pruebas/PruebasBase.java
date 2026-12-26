package rebalia.mod.pruebas;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSource;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rebalia.mod.RebaliaMod;

/** Pruebas dentro del juego: ./gradlew runGameTestServer */
@GameTestHolder(RebaliaMod.ID)
@PrefixGameTestTemplate(false)
public final class PruebasBase {
    private PruebasBase() {
    }

    @GameTest(template = "vacio")
    public static void elComandoVersionResponde(GameTestHelper prueba) {
        List<String> mensajes = new ArrayList<>();
        CommandSource oyente = new CommandSource() {
            @Override
            public void sendSystemMessage(Component mensaje) {
                mensajes.add(mensaje.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        var servidor = prueba.getLevel().getServer();
        servidor.getCommands().performPrefixedCommand(
                servidor.createCommandSourceStack().withSource(oyente), "rebalia version");
        prueba.assertTrue(mensajes.size() == 1 && mensajes.getFirst().contains("Rebalia Mod"),
                "Se esperaba la versión y llegó: " + mensajes);
        prueba.succeed();
    }
}
