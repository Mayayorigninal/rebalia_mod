package rebalia.mod.charla;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Pasa a letra de Minecraft lo escrito entre asteriscos: *cursiva* y **negrita**. */
public final class Formato {
    private static final Pattern MARCA = Pattern.compile("\\*\\*(.+?)\\*\\*|\\*(.+?)\\*");

    private Formato() {
    }

    public static MutableComponent leer(String texto) {
        MutableComponent todo = Component.empty();
        Matcher marca = MARCA.matcher(texto);
        int desde = 0;
        while (marca.find()) {
            todo.append(texto.substring(desde, marca.start()));
            todo.append(marca.group(1) != null ? Component.literal(marca.group(1)).withStyle(ChatFormatting.BOLD)
                    : Component.literal(marca.group(2)).withStyle(ChatFormatting.ITALIC));
            desde = marca.end();
        }
        return todo.append(texto.substring(desde));
    }
}
