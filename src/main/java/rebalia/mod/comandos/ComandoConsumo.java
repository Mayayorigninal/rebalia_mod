package rebalia.mod.comandos;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import rebalia.mod.poblacion.Consumo;
import rebalia.mod.poblacion.Poblacion;
import rebalia.mod.poblacion.Vecino;

/** «/rebalia consumo»: cuánto tiempo del servidor usan los NPCs y quiénes usan más. */
final class ComandoConsumo {
    private static final int MAYORES = 5;

    private ComandoConsumo() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> crear() {
        return Commands.literal("consumo").requires(Comandos::administra)
                .executes(contexto -> mostrar(contexto.getSource()));
    }

    private static int mostrar(CommandSourceStack quien) throws CommandSyntaxException {
        Poblacion poblacion = Comandos.poblacion();
        Consumo consumo = poblacion.consumo();
        long cerca = cuantos(poblacion, Vecino.Nivel.CERCA);
        long lejos = cuantos(poblacion, Vecino.Nivel.LEJOS);
        Comandos.decir(quien, Component.literal("NPCs: " + cerca + " cerca, " + lejos + " lejos, "
                + (poblacion.vecinos().size() - cerca - lejos) + " sin nadie que los vea").withStyle(ChatFormatting.GOLD));
        Comandos.decir(quien, "Último minuto: " + ms(consumo.promedio()) + " ms por tick en promedio, "
                + ms(consumo.entreLosPeores(5)) + " en el 5 % más pesado, " + ms(consumo.entreLosPeores(0)) + " el peor");
        for (Consumo.Parte parte : Consumo.Parte.values()) {
            Comandos.decir(quien, "  " + parte.nombre + ": " + ms(consumo.promedio(parte)));
        }
        if (!consumo.mayores().isEmpty()) {
            StringBuilder lista = new StringBuilder("Los que más usaron: ");
            for (Consumo.Gasto gasto : consumo.mayores().subList(0, Math.min(MAYORES, consumo.mayores().size()))) {
                lista.append(gasto.id()).append(" (").append(ms(gasto.milisegundos())).append(") ");
            }
            Comandos.decir(quien, lista.toString());
        }
        Comandos.decir(quien, Component.literal("El servidor completo tiene 50 ms por tick. Aquí no se cuenta lo que "
                + "Minecraft gasta por su cuenta en cada criatura.").withStyle(ChatFormatting.GRAY));
        return (int) (consumo.promedio() * 1000);
    }

    private static long cuantos(Poblacion poblacion, Vecino.Nivel nivel) {
        return poblacion.vecinos().stream().filter(vecino -> vecino.nivel() == nivel).count();
    }

    private static String ms(double valor) {
        return String.format(Locale.ROOT, "%.3f", valor);
    }
}
