package rebalia.mod.comandos;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import rebalia.mod.datos.Hora;
import rebalia.mod.datos.Posicion;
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
                .then(Commands.literal("dia").then(quien().executes(contexto -> dia(contexto.getSource(), vecino(contexto)))))
                .then(Commands.literal("ir").then(quien().executes(contexto -> ir(contexto.getSource(), vecino(contexto)))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> quien() {
        return Commands.argument("id", StringArgumentType.word()).suggests((contexto, opciones) ->
                SharedSuggestionProvider.suggest(Comandos.poblacion().datos().fichas().keySet(), opciones));
    }

    private static Vecino vecino(CommandContext<CommandSourceStack> contexto) throws CommandSyntaxException {
        String id = StringArgumentType.getString(contexto, "id");
        Vecino vecino = Comandos.poblacion().vecino(id);
        if (vecino == null) {
            throw Comandos.ERROR.create("No hay ningún NPC con el id «" + id + "»");
        }
        return vecino;
    }

    private static Tramo ahora(Vecino vecino) {
        ServerLevel nivel = vecino.poblacion().nivel(vecino);
        long hora = Poblacion.hora(nivel);
        return vecino.plan(hora, Poblacion.ritmo(nivel)).tramo(hora);
    }

    private static int lista(CommandSourceStack quien) throws CommandSyntaxException {
        Poblacion poblacion = Comandos.poblacion();
        for (Vecino vecino : poblacion.vecinos()) {
            String hace = poblacion.nivel(vecino) == null ? "su mundo no existe"
                    : ahora(vecino).actividad().nombre() + " en " + ahora(vecino).destino().nombre();
            Comandos.decir(quien, Component.literal(vecino.ficha().id()).withStyle(ChatFormatting.AQUA)
                    .append(Component.literal(" " + vecino.ficha().nombre() + ": " + hace).withStyle(ChatFormatting.WHITE)));
        }
        return poblacion.vecinos().size();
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
