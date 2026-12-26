package rebalia.mod.comandos;

import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.server.level.ServerPlayer;
import rebalia.mod.RebaliaMod;
import rebalia.mod.Registros;
import rebalia.mod.dinero.Cuenta;
import rebalia.mod.mercado.Bolsa;
import rebalia.mod.mercado.Caja;
import rebalia.mod.mercado.Dinero;
import rebalia.mod.mercado.Mercado;

/** «/rebalia dinero»: ver y corregir la cuenta de un jugador. También lo pueden usar otros mods, y todo queda en el registro. */
final class ComandoDinero {
    private static final String JUGADOR = "jugador";
    private static final String CANTIDAD = "cantidad";
    private static final String TIENDA = "tienda";

    private ComandoDinero() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> crear() {
        return Commands.literal("dinero").requires(Comandos::administra)
                .then(Commands.literal("ver").then(jugador().executes(ComandoDinero::ver)))
                .then(Commands.literal("dar").then(jugador().then(cantidad(1).executes(ComandoDinero::dar))))
                .then(Commands.literal("quitar").then(jugador().then(cantidad(1).executes(ComandoDinero::quitar))))
                .then(Commands.literal("poner").then(jugador().then(cantidad(0).executes(ComandoDinero::poner))))
                .then(Commands.literal("surtir").then(Commands.argument(TIENDA, StringArgumentType.string())
                        .suggests((contexto, opciones) -> SharedSuggestionProvider.suggest(Comandos.poblacion().datos().tiendas().keySet()
                                .stream().map(StringArgumentType::escapeIfRequired), opciones))
                        .executes(ComandoDinero::surtir)));
    }

    /** Un nombre, porque también se le puede dar a quien no está conectado. */
    private static RequiredArgumentBuilder<CommandSourceStack, String> jugador() {
        return Commands.argument(JUGADOR, StringArgumentType.word()).suggests((contexto, opciones) ->
                SharedSuggestionProvider.suggest(mercado().buzon().conocidos().values(), opciones));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Long> cantidad(long minimo) {
        return Commands.argument(CANTIDAD, LongArgumentType.longArg(minimo, Cuenta.MAXIMO));
    }

    private static Mercado mercado() throws CommandSyntaxException {
        if (RebaliaMod.mercado() == null) {
            throw Comandos.ERROR.create("El servidor todavía está abriendo");
        }
        return RebaliaMod.mercado();
    }

    private static UUID quien(CommandContext<CommandSourceStack> contexto) throws CommandSyntaxException {
        String nombre = StringArgumentType.getString(contexto, JUGADOR);
        UUID quien = mercado().buzon().buscar(nombre);
        if (quien == null) {
            throw Comandos.ERROR.create("Nadie que se llame «" + nombre + "» ha entrado a este servidor");
        }
        return quien;
    }

    private static ServerPlayer conectado(CommandContext<CommandSourceStack> contexto) throws CommandSyntaxException {
        ServerPlayer jugador = contexto.getSource().getServer().getPlayerList().getPlayer(quien(contexto));
        if (jugador == null) {
            throw Comandos.ERROR.create("No está conectado, y su cuenta está en su archivo. Mientras tanto solo se le puede dar");
        }
        return jugador;
    }

    // ---- Órdenes ----

    private static int ver(CommandContext<CommandSourceStack> contexto) throws CommandSyntaxException {
        ServerPlayer jugador = conectado(contexto);
        Cuenta cuenta = jugador.getData(Registros.CUENTA);
        long tiene = Caja.tiene(jugador);
        long hoy = cuenta.topes().dia() == Caja.hoy.getAsLong() ? cuenta.topes().total() : 0;
        Comandos.decir(contexto.getSource(), jugador.getGameProfile().getName() + " tiene " + Dinero.texto(cuenta.saldo())
                + " en su cuenta y " + Dinero.numero(tiene - cuenta.saldo()) + " encima. Hoy los NPCs le han pagado " + Dinero.numero(hoy));
        return (int) Math.min(tiene, Integer.MAX_VALUE);
    }

    private static int dar(CommandContext<CommandSourceStack> contexto) throws CommandSyntaxException {
        UUID quien = quien(contexto);
        long cantidad = LongArgumentType.getLong(contexto, CANTIDAD);
        if (contexto.getSource().getServer().getPlayerList().getPlayer(quien) != null) {
            return mover(contexto, cantidad);
        }
        if (!mercado().regalar(quien, "El servidor", cantidad)) {
            throw Comandos.ERROR.create("No se pudo guardar. No se dio nada");
        }
        Comandos.decir(contexto.getSource(), "No está conectado. Recibirá " + Dinero.texto(cantidad) + " cuando entre");
        return 1;
    }

    private static int quitar(CommandContext<CommandSourceStack> contexto) throws CommandSyntaxException {
        return mover(contexto, -LongArgumentType.getLong(contexto, CANTIDAD));
    }

    private static int poner(CommandContext<CommandSourceStack> contexto) throws CommandSyntaxException {
        return mover(contexto, LongArgumentType.getLong(contexto, CANTIDAD) - conectado(contexto).getData(Registros.CUENTA).saldo());
    }

    /** Solo su cuenta. Las monedas que lleva encima no se tocan. */
    private static int mover(CommandContext<CommandSourceStack> contexto, long cuanto) throws CommandSyntaxException {
        ServerPlayer jugador = conectado(contexto);
        String motivo = Caja.hacer(jugador, new Caja.Movimiento("comando", contexto.getSource().getTextName(), "", cuanto), (Bolsa bolsa) ->
                bolsa.moverSaldo(cuanto) ? null : cuanto < 0 ? "En su cuenta no hay tanto" : "Su cuenta no puede guardar tanto");
        if (motivo != null) {
            throw Comandos.ERROR.create(motivo);
        }
        Comandos.decir(contexto.getSource(), jugador.getGameProfile().getName() + " tiene ahora "
                + Dinero.texto(jugador.getData(Registros.CUENTA).saldo()) + " en su cuenta");
        return 1;
    }

    private static int surtir(CommandContext<CommandSourceStack> contexto) throws CommandSyntaxException {
        String tienda = StringArgumentType.getString(contexto, TIENDA);
        if (!Comandos.poblacion().datos().tiendas().containsKey(tienda)) {
            throw Comandos.ERROR.create("No existe la tienda «" + tienda + "»");
        }
        mercado().surtir(tienda);
        Comandos.decir(contexto.getSource(), "La tienda «" + tienda + "» vuelve a tener todo");
        return 1;
    }
}
