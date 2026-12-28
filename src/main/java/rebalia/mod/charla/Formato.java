package rebalia.mod.charla;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import rebalia.mod.dialogo.Parte;

/** Pasa a letra de Minecraft lo escrito entre asteriscos: *cursiva* y **negrita**. */
public final class Formato {
    private static final Pattern MARCA = Pattern.compile("\\*\\*(.+?)\\*\\*|\\*(.+?)\\*");

    private static final int COLOR_DE_RUMOR = 0xC9A6F0;
    private static final int COLOR_DE_EVENTO = 0x8FD6C4;
    /** Lo que lleva {@code Style.getInsertion()} en un rumor y en algo que pasó, para que una ventana pueda dibujarlos a su manera. */
    public static final String RUMOR = "rebalia:rumor";
    public static final String EVENTO = "rebalia:evento";

    private Formato() {
    }

    /** Junta lo que se lee, con el rumor de otro color y su aviso al ponerle el ratón encima. */
    static MutableComponent leer(List<Parte> partes, HolderLookup.Provider registros) {
        MutableComponent todo = Component.empty();
        for (Parte una : partes) {
            MutableComponent texto = leer(una.texto());
            if (!una.objeto().isEmpty()) {
                texto.append(" ").append(Objetos.nombre(una.objeto(), registros));
            }
            todo.append(todo.getSiblings().isEmpty() ? "" : " ").append(switch (una.clase()) {
                case DICHO -> texto;
                case RUMOR -> texto.withStyle(estilo -> estilo.withColor(COLOR_DE_RUMOR).withInsertion(RUMOR)
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Rumor: es lo que se cuenta. Puede no ser cierto"))));
                case EVENTO -> texto.withStyle(estilo -> estilo.withColor(COLOR_DE_EVENTO).withInsertion(EVENTO)
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Esto pasó de verdad"))));
            });
        }
        return todo;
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
