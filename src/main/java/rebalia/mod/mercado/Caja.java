package rebalia.mod.mercado;

import com.mojang.logging.LogUtils;
import java.time.LocalDate;
import java.util.function.LongSupplier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.slf4j.Logger;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;
import rebalia.mod.Registros;
import rebalia.mod.dinero.Cuenta;

/**
 * La única puerta por la que se mueve dinero en el inventario o en la cuenta de alguien. Cobra, entrega y registra, o no
 * hace nada: se ensaya en una {@link Bolsa} y solo se pone en uso si todo cupo, alcanzó y la suma cuadra.
 *
 * <p>Las monedas y la cuenta viven en el archivo del jugador, así que un servidor que se cae vuelve a un momento en que
 * las dos estaban de acuerdo.
 */
public final class Caja {
    private static final Logger REGISTRO = LogUtils.getLogger();
    /** Los topes son por día de verdad. Las pruebas lo adelantan. */
    public static LongSupplier hoy = () -> LocalDate.now().toEpochDay();

    /** Lo que alguien dice al pasar, para no pagarle de más. */
    static final String SIN_ESPACIO = "No te cabe. Haz espacio en tu inventario";
    static final String NO_LE_ALCANZA = "No te alcanza";
    private static final String NO_SE_PUDO = "No se pudo. Avísale a quien administra el servidor";

    /**
     * @param quien  la tienda o el NPC que paga
     * @param maximo lo más que ese le paga a un jugador por día, o 0 si no tiene
     */
    public record Tope(String quien, long maximo) {
    }

    /**
     * Lo que se escribe en el registro.
     *
     * @param tipo   una palabra, como «compra»
     * @param con    la tienda, el NPC o quien sea
     * @param cambia cuánto dinero gana el jugador en total, o pierde si es negativo
     * @param tope   si lo que gana cuenta para el tope, o null
     */
    public record Movimiento(String tipo, String con, String detalle, long cambia, Tope tope) {
        public Movimiento(String tipo, String con, String detalle, long cambia) {
            this(tipo, con, detalle, cambia, null);
        }
    }

    /** Lo que hay que hacer. Devuelve por qué no se pudo, o null si salió bien. */
    @FunctionalInterface
    public interface Pasos {
        String hacer(Bolsa bolsa);
    }

    private Caja() {
    }

    /** @return por qué no se pudo, para decírselo al jugador, o null si se hizo */
    public static String hacer(ServerPlayer jugador, Movimiento movimiento, Pasos pasos) {
        if (!puedeUsarla(jugador)) {
            return "Ahora no puedes hacer eso";
        }
        Cuenta cuenta = jugador.getData(Registros.CUENTA);
        if (movimiento.tope() != null && movimiento.cambia() > queda(jugador, movimiento.tope())) {
            return "Hoy ya no te puede pagar tanto. Vuelve mañana";
        }
        var bolsa = new Bolsa(jugador);
        long antes = bolsa.total();
        String motivo = pasos.hacer(bolsa);
        if (motivo != null) {
            return motivo;
        }
        if (!bolsa.entregarLoQueSeDebe()) {
            return "Tu cuenta está llena";
        }
        if (bolsa.total() - antes != movimiento.cambia()) {
            REGISTRO.error("Se detuvo un pago que no cuadraba: {} tenía {}, quedaría en {} y era {}", jugador.getGameProfile().getName(),
                    antes, bolsa.total(), movimiento);
            return NO_SE_PUDO;
        }
        bolsa.ponerEnUso(cuenta);
        if (movimiento.tope() != null) {
            cuenta.topes().anotar(movimiento.tope().quien(), movimiento.cambia(), hoy.getAsLong());
        }
        jugador.containerMenu.broadcastChanges();
        anotar(jugador, movimiento, bolsa.encima(), bolsa.saldo());
        return null;
    }

    static void anotar(ServerPlayer jugador, Movimiento movimiento, long encima, long saldo) {
        if (RebaliaMod.mercado() != null) {
            RebaliaMod.mercado().libro().anotar(movimiento, jugador.getGameProfile().getName(), jugador.getUUID(), encima, saldo);
        }
    }

    /** Las máquinas de otros mods también se hacen pasar por jugadores. */
    static boolean puedeUsarla(ServerPlayer jugador) {
        return !(jugador instanceof FakePlayer) && jugador.isAlive() && !jugador.isSpectator() && !jugador.hasDisconnected();
    }

    /** Cuánto se le puede pagar todavía hoy. */
    public static long queda(ServerPlayer jugador, Tope tope) {
        return jugador.getData(Registros.CUENTA).topes().queda(tope.quien(), tope.maximo(), Ajustes.TOPE_TOTAL.get(), hoy.getAsLong());
    }

    /** Lo que tiene entre monedas y cuenta. */
    public static long tiene(ServerPlayer jugador) {
        return new Bolsa(jugador).total();
    }

    // ---- Los movimientos más simples ----

    public static String cobrar(ServerPlayer jugador, long cantidad, String con, String detalle) {
        return hacer(jugador, new Movimiento("cobro", con, detalle, -cantidad), bolsa -> bolsa.cobrar(cantidad) ? null : NO_LE_ALCANZA);
    }

    /** @param tope null si no cuenta para ninguno */
    public static String pagar(ServerPlayer jugador, long cantidad, String con, String detalle, Tope tope) {
        return hacer(jugador, new Movimiento("pago", con, detalle, cantidad, tope), bolsa -> {
            bolsa.pagar(cantidad);
            return null;
        });
    }
}
