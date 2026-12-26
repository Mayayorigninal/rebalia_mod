package rebalia.mod.mercado;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;
import rebalia.mod.Registros;
import rebalia.mod.charla.MemoriaGuardada;
import rebalia.mod.dialogo.Memoria;
import rebalia.mod.dialogo.Misiones;

/** El dinero de una misión, que FTB Quests pide con «/rebalia mision pagar» al completarla. */
public final class PremioDeMision {
    private PremioDeMision() {
    }

    /**
     * Uno de una sola vez se paga completo y nunca se repite, aunque alguien reinicie la misión. Uno repetible cuenta
     * para lo que los NPCs le pueden pagar al día: si ya no le toca todo, recibe lo que falte para el tope.
     *
     * @return cuánto se le pagó
     */
    public static long pagar(ServerPlayer jugador, String mision, long cantidad, boolean repetible) {
        Memoria memoria = jugador.getData(Registros.MEMORIA);
        if (!repetible && Misiones.yaCobro(memoria, mision)) {
            return 0;
        }
        var tope = repetible ? new Caja.Tope("mision/" + mision, Ajustes.TOPE_POR_TIENDA.get()) : null;
        long paga = repetible ? Math.min(cantidad, Caja.queda(jugador, tope)) : cantidad;
        if (paga <= 0) {
            decir(jugador, "Hoy ya ganaste todo lo que se puede. La misión no te pagó", ChatFormatting.YELLOW);
            return 0;
        }
        if (Caja.pagar(jugador, paga, "misión", mision, tope) == null) {
            decir(jugador, "Ganaste " + Dinero.texto(paga) + (paga < cantidad ? ". Hoy ya no se te puede pagar más" : ""),
                    ChatFormatting.GOLD);
        } else if (repetible || !RebaliaMod.mercado().regalar(jugador.getUUID(), "La misión", paga)) {
            // Murió justo al terminarla. Lo de una sola vez le llega a su cuenta; lo que se repite, lo gana en la próxima.
            return 0;
        }
        if (!repetible) {
            Misiones.anotarPremio(memoria, mision, paga, MemoriaGuardada.ahora(jugador.server));
        }
        return paga;
    }

    private static void decir(ServerPlayer jugador, String texto, ChatFormatting color) {
        jugador.sendSystemMessage(Component.literal(texto).withStyle(color));
    }
}
