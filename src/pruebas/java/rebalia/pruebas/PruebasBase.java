package rebalia.pruebas;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.commands.CommandSource;
import net.minecraft.core.Registry;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rebalia.mod.RebaliaMod;

/** Pruebas dentro del juego: ./gradlew runGameTestServer */
@GameTestHolder(RebaliaMod.ID)
@PrefixGameTestTemplate(false)
public final class PruebasBase {
    private static final Pattern ETIQUETA = Pattern.compile("(\\w+)/tags/(\\w+)/(.+)\\.json");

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

    /** Si una etiqueta nombra algo que no existe, Minecraft la tira entera y solo lo dice en el registro. */
    @GameTest(template = "vacio")
    public static void todasLasEtiquetasCargan(GameTestHelper prueba) throws IOException {
        Path datos = ModList.get().getModFileById(RebaliaMod.ID).getFile().findResource("data");
        List<String> hay = new ArrayList<>();
        List<String> faltan = new ArrayList<>();
        try (var archivos = Files.walk(datos)) {
            for (Path uno : archivos.toList()) {
                // «rebalia_mod/tags/item/buen_regalo.json»: de quién es, de qué son y cómo se llama.
                Matcher partes = ETIQUETA.matcher(datos.relativize(uno).toString().replace('\\', '/'));
                if (partes.matches()) {
                    hay.add(partes.group());
                    if (!tieneAlgo(prueba, partes.group(2), ResourceLocation.fromNamespaceAndPath(partes.group(1), partes.group(3)))) {
                        faltan.add(partes.group());
                    }
                }
            }
        }
        prueba.assertTrue(hay.size() >= 3, "No encontró las etiquetas del mod: " + hay);
        prueba.assertTrue(faltan.isEmpty(), "No cargaron, o están vacías: " + faltan + ". El registro dice por qué, en «Couldn't load tag»");
        prueba.succeed();
    }

    private static boolean tieneAlgo(GameTestHelper prueba, String deQue, ResourceLocation cual) {
        ResourceKey<Registry<Object>> registro = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace(deQue));
        return prueba.getLevel().registryAccess().registryOrThrow(registro).getTag(TagKey.create(registro, cual)).filter(una -> una.size() > 0).isPresent();
    }
}
