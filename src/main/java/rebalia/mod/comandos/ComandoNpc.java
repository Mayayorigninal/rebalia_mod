package rebalia.mod.comandos;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import rebalia.mod.RebaliaMod;
import rebalia.mod.datos.Hora;
import rebalia.mod.datos.Parecidos;
import rebalia.mod.datos.Posicion;
import rebalia.mod.dialogo.Dialogo;
import rebalia.mod.poblacion.Poblacion;
import rebalia.mod.poblacion.Vecino;
import rebalia.mod.rutina.Plan;
import rebalia.mod.rutina.Tramo;

/** «/rebalia npc»: dónde está cada quien, qué hace hoy y cómo llegar con él. */
final class ComandoNpc {
    private ComandoNpc() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> crear() {
        return Commands.literal("npc").requires(Comandos::administra)
                .then(Commands.literal("lista").executes(contexto -> lista(contexto.getSource())))
                .then(Commands.literal("hablar").then(quien().executes(contexto -> hablar(contexto, null))
                        .then(Commands.argument("parte", StringArgumentType.word()).suggests(ComandoNpc::partes)
                                .executes(contexto -> hablar(contexto, StringArgumentType.getString(contexto, "parte"))))))
                .then(Commands.literal("dia").then(quien().executes(contexto -> dia(contexto.getSource(), vecino(contexto)))))
                .then(Commands.literal("difuntos").executes(contexto -> difuntos(contexto.getSource())))
                .then(Commands.literal("revivir").then(difunto().executes(contexto -> revivir(contexto.getSource(), vecino(contexto)))))
                .then(Commands.literal("reemplazar").then(difunto().executes(contexto -> reemplazar(contexto.getSource(), vecino(contexto)))))
                .then(Commands.literal("ir").then(quien().executes(contexto -> ir(contexto.getSource(), vecino(contexto)))));
    }

    static RequiredArgumentBuilder<CommandSourceStack, String> quien() {
        return Commands.argument("id", StringArgumentType.word()).suggests((contexto, opciones) ->
                SharedSuggestionProvider.suggest(Comandos.poblacion().datos().fichas().keySet(), opciones));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> difunto() {
        return Commands.argument("id", StringArgumentType.word()).suggests((contexto, opciones) ->
                SharedSuggestionProvider.suggest(Comandos.poblacion().difuntos().todos().keySet(), opciones));
    }

    static Vecino vecino(CommandContext<CommandSourceStack> contexto) throws CommandSyntaxException {
        String id = StringArgumentType.getString(contexto, "id");
        Vecino vecino = Comandos.poblacion().vecino(id);
        if (vecino == null) {
            throw Comandos.ERROR.create("No hay ningún NPC con el id «" + id + "»");
        }
        return vecino;
    }

    private static CompletableFuture<Suggestions> partes(CommandContext<CommandSourceStack> contexto,
                                                         SuggestionsBuilder opciones) throws CommandSyntaxException {
        Dialogo dialogo = vecino(contexto).ficha().dialogo();
        return SharedSuggestionProvider.suggest(dialogo == null ? Set.of() : dialogo.partes().keySet(), opciones);
    }

    /** Empieza su diálogo desde donde sea, y si se dice una parte, justo en ella. */
    private static int hablar(CommandContext<CommandSourceStack> contexto, String parte) throws CommandSyntaxException {
        Vecino vecino = vecino(contexto);
        Dialogo dialogo = vecino.ficha().dialogo();
        String nombre = vecino.ficha().nombre();
        if (dialogo == null && vecino.ficha().tienda() != null && parte == null) {
            RebaliaMod.mercado().abrir(contexto.getSource().getPlayerOrException(), vecino, vecino.ficha().tienda(), true);
            return 1;
        }
        if (dialogo == null) {
            throw Comandos.ERROR.create(nombre + " no tiene diálogo. Escribe el campo «dialogo» en su archivo");
        }
        if (parte != null && !dialogo.partes().containsKey(parte)) {
            throw Comandos.ERROR.create("El diálogo «" + dialogo.id() + "» no tiene la parte «" + parte + "»"
                    + Parecidos.pista(parte, dialogo.partes().keySet()));
        }
        if (vecino.poblacion().nivel(vecino) == null) {
            throw Comandos.ERROR.create("Su mundo no existe");
        }
        if (!RebaliaMod.charlas().hablarDeLejos(contexto.getSource().getPlayerOrException(), vecino, parte)) {
            throw Comandos.ERROR.create("Ahora no se cumple ninguna regla de su «entrada»");
        }
        return 1;
    }

    private static Tramo ahora(Vecino vecino) {
        ServerLevel nivel = vecino.poblacion().nivel(vecino);
        long hora = Poblacion.hora(nivel);
        return vecino.plan(hora, Poblacion.ritmo(nivel)).tramo(hora);
    }

    private static int lista(CommandSourceStack quien) throws CommandSyntaxException {
        Poblacion poblacion = Comandos.poblacion();
        for (Vecino vecino : poblacion.vecinos()) {
            String hace = vecino.falta() ? "murió" : poblacion.nivel(vecino) == null ? "su mundo no existe"
                    : ahora(vecino).actividad().nombre() + " en " + ahora(vecino).destino().nombre();
            Comandos.decir(quien, Component.literal(vecino.ficha().id()).withStyle(ChatFormatting.AQUA)
                    .append(Component.literal(" " + vecino.ficha().nombre() + ": " + hace).withStyle(ChatFormatting.WHITE)));
        }
        return poblacion.vecinos().size();
    }

    // ---- Los que murieron ----

    private static int difuntos(CommandSourceStack quien) throws CommandSyntaxException {
        var todos = Comandos.poblacion().difuntos().todos();
        if (todos.isEmpty()) {
            Comandos.decir(quien, Component.literal("Nadie ha muerto, o ya llegó alguien en su lugar"));
        }
        todos.forEach((id, difunto) -> Comandos.decir(quien, Component.literal(id).withStyle(ChatFormatting.AQUA)
                .append(Component.literal(" " + difunto.causa()).withStyle(ChatFormatting.WHITE))));
        return todos.size();
    }

    private static int revivir(CommandSourceStack quien, Vecino vecino) throws CommandSyntaxException {
        exigirDifunto(vecino);
        vecino.poblacion().difuntos().revivir(vecino);
        Comandos.decir(quien, Component.literal(vecino.ficha().nombre() + " vive otra vez"));
        return 1;
    }

    private static int reemplazar(CommandSourceStack quien, Vecino vecino) throws CommandSyntaxException {
        exigirDifunto(vecino);
        vecino.poblacion().difuntos().reemplazar(vecino);
        Comandos.decir(quien, Component.literal("Alguien viene a ocupar el lugar de " + vecino.ficha().nombre()));
        return 1;
    }

    private static void exigirDifunto(Vecino vecino) throws CommandSyntaxException {
        if (!vecino.falta()) {
            throw Comandos.ERROR.create(vecino.ficha().nombre() + " está con vida");
        }
    }

    /** Su día de hoy, con las horas a las que de verdad sale y llega. */
    private static int dia(CommandSourceStack quien, Vecino vecino) throws CommandSyntaxException {
        ServerLevel nivel = nivel(vecino);
        long hora = Poblacion.hora(nivel);
        Plan plan = vecino.plan(hora, Poblacion.ritmo(nivel));
        Set<Tramo> ahora = Set.of(plan.tramo(hora));
        Comandos.decir(quien, Component.literal(vecino.ficha().nombre() + ", son las " + Hora.deTicks(hora))
                .withStyle(ChatFormatting.GOLD));
        for (Tramo tramo : plan.tramos()) {
            String texto = Hora.deTicks((long) plan.comienzo() + tramo.inicio()) + " "
                    + tramo.actividad().nombre() + " en " + tramo.destino().nombre()
                    + (tramo.ruta() == null ? "" : ", llega a las " + Hora.deTicks((long) plan.comienzo() + tramo.llegada()));
            Comandos.decir(quien, Component.literal((ahora.contains(tramo) ? "▶ " : "   ") + texto)
                    .withStyle(ahora.contains(tramo) ? ChatFormatting.GREEN : ChatFormatting.WHITE));
        }
        return 1;
    }

    private static int ir(CommandSourceStack quien, Vecino vecino) throws CommandSyntaxException {
        ServerLevel nivel = nivel(vecino);
        var cuerpo = vecino.cuerpo();
        Posicion p = vecino.dondeLeToca(Poblacion.hora(nivel), Poblacion.ritmo(nivel));
        if (cuerpo != null) {
            p.poner(cuerpo.getX(), cuerpo.getY(), cuerpo.getZ(), cuerpo.getYRot());
        }
        quien.getPlayerOrException().teleportTo(nivel, p.x, p.y, p.z, p.giro, 0);
        return 1;
    }

    private static ServerLevel nivel(Vecino vecino) throws CommandSyntaxException {
        ServerLevel nivel = vecino.poblacion().nivel(vecino);
        if (nivel == null) {
            throw Comandos.ERROR.create("El mundo «" + vecino.ficha().mundo() + "» no existe en este servidor");
        }
        return nivel;
    }
}
