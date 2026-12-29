package rebalia.mod.comandos;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import rebalia.mod.RebaliaMod;
import rebalia.mod.charla.Oidas;
import rebalia.mod.charla.Recordador;
import rebalia.mod.charla.RedDeFrases;
import rebalia.mod.dialogo.Trozo;
import rebalia.mod.editor.MesaDeFrases;

/** «/rebalia frase»: las últimas que oíste, con un clic para corregir cada una o decir que no te gusta. */
final class ComandoFrase {
    private static final int LAS_ULTIMAS = 8;
    private static final String COMANDO = "/rebalia frase ";
    /** Lo más que Minecraft deja escribir en el chat. */
    private static final int CABE_EN_EL_CHAT = 256;

    private ComandoFrase() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> crear() {
        return Commands.literal("frase").requires(ComandoEditar::puede)
                .executes(contexto -> lista(contexto.getSource().getPlayerOrException()))
                .then(Commands.literal("cambiar").then(numero().then(Commands.argument("texto", StringArgumentType.greedyString())
                        .executes(contexto -> corregir(contexto, RedDeFrases.CAMBIAR, StringArgumentType.getString(contexto, "texto"))))))
                .then(Commands.literal("no_me_gusta").then(numero().executes(contexto -> corregir(contexto, RedDeFrases.NO_ME_GUSTA, ""))))
                .then(Commands.literal("nota").then(numero().then(Commands.argument("texto", StringArgumentType.greedyString())
                        .executes(contexto -> corregir(contexto, RedDeFrases.SOLO_NOTA, StringArgumentType.getString(contexto, "texto"))))))
                .then(Commands.literal("volver").then(numero().executes(contexto -> corregir(contexto, RedDeFrases.VOLVER, ""))));
    }

    /** Lo que ha hablado con cada personaje. Lo puede usar cualquiera; corregirlo, no. */
    static LiteralArgumentBuilder<CommandSourceStack> historial() {
        return Commands.literal("historial").executes(contexto -> {
            Recordador.pedir(contexto.getSource().getPlayerOrException(), "");
            return 1;
        });
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Integer> numero() {
        return Commands.argument("numero", IntegerArgumentType.integer(1));
    }

    private static int lista(ServerPlayer jugador) {
        List<Oidas.Oida> suyas = new ArrayList<>(RebaliaMod.oidas().de(jugador, LAS_ULTIMAS));
        if (suyas.isEmpty()) {
            jugador.sendSystemMessage(Component.literal("Todavía no has oído a nadie. Habla con un NPC y escribe esto otra vez"));
            return 0;
        }
        // La más nueva queda abajo, junto a donde se escribe.
        Collections.reverse(suyas);
        jugador.sendSystemMessage(Component.literal("Lo último que oíste:").withStyle(ChatFormatting.GOLD));
        suyas.forEach(una -> jugador.sendSystemMessage(renglon(una)));
        return suyas.size();
    }

    private static Component renglon(Oidas.Oida una) {
        Trozo trozo = una.trozo();
        String cambiar = COMANDO + "cambiar " + una.numero() + " " + trozo.texto();
        MutableComponent todo = Component.literal(una.quien() + ": " + trozo.dicho() + " ");
        todo.append(cambiar.length() > CABE_EN_EL_CHAT
                ? Component.literal("[Muy larga para el chat] ").withStyle(ChatFormatting.DARK_GRAY)
                : boton("Corregir", ClickEvent.Action.SUGGEST_COMMAND, cambiar, "Cambia el texto y presiona Enter.\n" + deDonde(trozo)));
        if (!trozo.marcado()) {
            todo.append(boton("No me gusta", ClickEvent.Action.RUN_COMMAND, COMANDO + "no_me_gusta " + una.numero(),
                    "La marca para rehacerla. Mientras, solo la dirán si no tienen otra"));
        }
        todo.append(boton("Explicar", ClickEvent.Action.SUGGEST_COMMAND, COMANDO + "nota " + una.numero() + " ",
                "Escribe qué tiene de malo, para quien la reescriba. La frase sigue igual"));
        if (trozo.marcado() || !trozo.texto().equals(trozo.original())) {
            todo.append(boton("Volver a la de antes", ClickEvent.Action.RUN_COMMAND, COMANDO + "volver " + una.numero(), "Decía: " + trozo.original()));
        }
        return todo;
    }

    private static String deDonde(Trozo trozo) {
        String codigo = trozo.origen().codigo();
        return "Es " + (codigo.isEmpty() ? "" : codigo + ", ") + "de " + trozo.origen().archivo();
    }

    private static Component boton(String nombre, ClickEvent.Action que, String comando, String explica) {
        return Component.literal("[" + nombre + "] ").withStyle(estilo -> estilo.withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent(que, comando))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(explica))));
    }

    private static int corregir(CommandContext<CommandSourceStack> contexto, int que, String texto) throws CommandSyntaxException {
        ServerPlayer jugador = contexto.getSource().getPlayerOrException();
        int numero = IntegerArgumentType.getInteger(contexto, "numero");
        boolean esNota = que == RedDeFrases.SOLO_NOTA;
        MesaDeFrases.corregir(jugador, new RedDeFrases.Corregir(numero, que, esNota ? "" : texto, List.of(), esNota ? texto : ""), error -> {
            Oidas.Oida una = RebaliaMod.oidas().buscar(jugador, numero);
            if (!error.isEmpty() || una == null) {
                jugador.sendSystemMessage(Component.literal(error).withStyle(ChatFormatting.RED));
                return;
            }
            jugador.sendSystemMessage(Component.literal(esNota ? "Guardado: la frase sigue igual" : que == RedDeFrases.NO_ME_GUSTA ? "Marcada para rehacerla. Mientras, solo la dirán si no tienen otra"
                    : "Desde ahora dirá: " + una.trozo().texto()).withStyle(ChatFormatting.GREEN));
        });
        return 1;
    }
}
