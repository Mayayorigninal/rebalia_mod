package rebalia.mod.comandos;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import rebalia.mod.RebaliaMod;
import rebalia.mod.mente.Aprecio;
import rebalia.mod.mente.Comunidad;
import rebalia.mod.mente.Interior;
import rebalia.mod.mente.Mente;
import rebalia.mod.mente.Necesidad;
import rebalia.mod.mente.Rasgo;
import rebalia.mod.poblacion.Vecino;

/** «/rebalia mente»: cómo es, qué siente y a quién quiere cada NPC. Es el único lugar donde se ven los números. */
final class ComandoMente {
    private static final int LAZOS_VISIBLES = 8;

    private ComandoMente() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> crear() {
        return Commands.literal("mente").requires(Comandos::administra)
                .then(Commands.literal("ver").then(ComandoNpc.quien().executes(contexto -> ver(contexto.getSource(), ComandoNpc.vecino(contexto)))))
                .then(Commands.literal("pueblo").executes(contexto -> pueblo(contexto.getSource())))
                .then(Commands.literal("sentir").then(ComandoNpc.quien().then(Commands.argument("suceso", StringArgumentType.word())
                        .suggests((contexto, opciones) -> SharedSuggestionProvider.suggest(
                                Comandos.poblacion().datos().reglas().hechos().keySet(), opciones))
                        .executes(contexto -> sentir(contexto, null))
                        .then(Commands.argument("por", EntityArgument.player()).executes(contexto ->
                                sentir(contexto, EntityArgument.getPlayer(contexto, "por")))))))
                .then(Commands.literal("olvidar_todo").then(Commands.literal("confirmar").executes(contexto -> olvidar(contexto.getSource()))));
    }

    private static Mente mente(Vecino vecino) throws CommandSyntaxException {
        Mente suya = vecino.poblacion().mentes().de(vecino);
        if (suya == null) {
            throw Comandos.ERROR.create(vecino.ficha().nombre() + " es de tipo «proposito»: no tiene mente");
        }
        return suya;
    }

    private static int ver(CommandSourceStack quien, Vecino vecino) throws CommandSyntaxException {
        Mente suya = mente(vecino);
        Comunidad pueblo = vecino.poblacion().mentes().pueblo();
        var calendario = pueblo.calendario();
        Interior interior = new Interior(pueblo, suya, quien.getPlayer() == null ? "@" : "@" + quien.getPlayer().getUUID());
        Comandos.decir(quien, Component.literal(vecino.ficha().nombre() + " " + suya.caracter().descripcion()).withStyle(ChatFormatting.GOLD));
        renglon(quien, "Carácter", Arrays.stream(Rasgo.values()).map(uno -> uno.nombre() + " " + suya.caracter().de(uno)).collect(Collectors.joining(", ")));
        renglon(quien, "Le importa", interior.leImporta() + "; cree en " + (suya.fe() == null ? "nada" : suya.fe().nombre() + " (" + suya.devocion().nombre() + ")"));
        renglon(quien, "Habla", suya.voz().nombre() + (suya.esAdulto() ? "" : ", menor de edad") + (suya.anhelo() == null ? "" : ", quiere " + suya.anhelo()));
        var siente = interior.sentimiento();
        renglon(quien, "Siente", siente == null ? "nada en especial" : siente.emocion().palabra() + " " + (int) suya.intensidad(siente, calendario)
                + ", porque " + interior.porque(siente));
        renglon(quien, "Ánimo", (int) suya.animo(calendario) + ", estrés " + (int) suya.estres() + " de 1000"
                + (suya.estaEnCrisis() ? ", en crisis hace " + suya.diasEnCrisis() + " días" : ""));
        renglon(quien, "Necesidades", Arrays.stream(Necesidad.values()).map(una -> una.nombre() + " " + (int) suya.nivel(una, calendario))
                .collect(Collectors.joining(", ")));
        if (suya.meta() != null) {
            renglon(quien, "Se propuso", suya.meta().que().name().toLowerCase(Locale.ROOT) + " con " + pueblo.quien(suya.meta().con()).nombre()
                    + ", intentos " + suya.meta().intentos());
        }
        if (!suya.cambios().isEmpty()) {
            renglon(quien, "Decidió", suya.cambios().getLast().motivo() + ", en «" + suya.cambios().getLast().punto() + "»");
        }
        var decidio = RebaliaMod.vigilancia().ultimaDecision(vecino);
        if (decidio != null) {
            renglon(quien, "Ante el peligro", decidio.ante().nombre().replace('_', ' ') + ": " + decidio.hace().frase());
        }
        if (quien.getPlayer() != null) {
            var porTi = interior.lazo();
            renglon(quien, "Por ti", "cariño %.0f, confianza %.0f, respeto %.0f, miedo %.0f, atracción %.0f. Te trata como %s".formatted(porTi.carino(), porTi.confianza(),
                    porTi.respeto(), porTi.miedo(), porTi.gusta(), interior.trato().nombre()));
            var dicho = suya.loDicho(interior.oyente());
            if (dicho != null && dicho.ultimo() != null) {
                renglon(quien, "  " + dicho.ultimo().accion().nombre(), dicho.ultimo().fin().nombre() + " (%.0f): ".formatted(dicho.ultimo().puntos())
                        + dicho.ultimo().razones().stream().map(una -> una.cual() + " %+.0f".formatted(una.cuanto())).collect(Collectors.joining(", ")));
            }
        }
        List<String> lazos = suya.lazos().keySet().stream()
                .sorted(Comparator.comparingDouble((String otra) -> -Math.abs(suya.aprecio(otra, calendario)))).limit(LAZOS_VISIBLES).toList();
        for (String otra : lazos) {
            var lazo = suya.lazos().get(otra);
            double cuanto = suya.aprecio(otra, calendario);
            renglon(quien, "  " + pueblo.quien(otra).nombre(), (lazo.esFamilia() ? lazo.es().palabra(pueblo.quien(otra).mujer()) + ", " : "")
                    + Aprecio.de(cuanto).nombre() + " " + (int) cuanto);
        }
        suya.vivencias().stream().sorted(Comparator.comparingDouble(una -> -una.fuerza())).limit(LAZOS_VISIBLES).forEach(una ->
                renglon(quien, "  Recuerda", interior.porque(una) + " (" + una.emocion().palabra() + " " + (int) una.fuerza() + ")"));
        return 1;
    }

    private static void renglon(CommandSourceStack quien, String que, String texto) {
        Comandos.decir(quien, Component.literal(que + ": ").withStyle(ChatFormatting.AQUA).append(Component.literal(texto).withStyle(ChatFormatting.WHITE)));
    }

    /** Un resumen de todos, para ver de un golpe si el pueblo está bien. */
    private static int pueblo(CommandSourceStack quien) throws CommandSyntaxException {
        Comunidad pueblo = Comandos.poblacion().mentes().pueblo();
        var mentes = pueblo.mentes();
        if (mentes.isEmpty()) {
            Comandos.decir(quien, "Ningún NPC tiene mente todavía");
            return 0;
        }
        double amigos = mentes.stream().mapToLong(una -> pueblo.lazosDe(una, Aprecio.AMISTAD)).average().orElse(0);
        double rivales = mentes.stream().mapToLong(una -> pueblo.lazosDe(una, Aprecio.DISGUSTO)).average().orElse(0);
        long solos = mentes.stream().filter(una -> pueblo.lazosDe(una, Aprecio.AMISTAD) == 0).count();
        renglon(quien, "Con mente", mentes.size() + "");
        renglon(quien, "Amigos y rivales por vecino", "%.1f y %.1f".formatted(amigos, rivales));
        renglon(quien, "Sin ningún amigo", solos + "");
        renglon(quien, "En crisis", mentes.stream().filter(Mente::estaEnCrisis).count() + "");
        renglon(quien, "Estrés promedio", "%.0f de 1000".formatted(mentes.stream().mapToDouble(Mente::estres).average().orElse(0)));
        return mentes.size();
    }

    private static int sentir(CommandContext<CommandSourceStack> contexto, ServerPlayer por) throws CommandSyntaxException {
        Vecino vecino = ComandoNpc.vecino(contexto);
        mente(vecino);
        String cual = StringArgumentType.getString(contexto, "suceso");
        if (!vecino.poblacion().datos().reglas().hechos().containsKey(cual)) {
            throw Comandos.ERROR.create("No existe el suceso «" + cual + "». Se escriben en mente/sucesos/");
        }
        vecino.poblacion().sentidos().paso(cual, por, vecino);
        return ver(contexto.getSource(), vecino);
    }

    private static int olvidar(CommandSourceStack quien) throws CommandSyntaxException {
        Comandos.poblacion().mentes().olvidarTodo(Comandos.poblacion());
        Comandos.decir(quien, "Todos olvidaron todo y se volvieron a conocer");
        return 1;
    }
}
