package rebalia.mod.mercado;

import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.server.level.ServerPlayer;
import rebalia.mod.dinero.Buzon;
import rebalia.mod.dinero.Monedas;
import rebalia.mod.mercado.Caja.Movimiento;
import rebalia.mod.mercado.RedDelMercado.Nota;
import rebalia.mod.mercado.RedDelMercado.Orden;

/** Lo que se puede hacer en el banco: depositar, retirar, cambiar unas monedas por otras y mandar dinero a alguien. */
final class Cajero {
    private static final String CON = "cajero";
    /** A cuántos se ofrece mandarles. A los demás se les escribe el nombre. */
    private static final int MAXIMO_DE_NOMBRES = 500;

    private Cajero() {
    }

    static RedDelMercado.VerCajero ver(ServerPlayer jugador, Bolsa bolsa, Buzon buzon, Nota nota, boolean abre) {
        List<String> otros = buzon.conocidos().entrySet().stream().filter(uno -> !uno.getKey().equals(jugador.getUUID()))
                .map(uno -> uno.getValue()).sorted(String.CASE_INSENSITIVE_ORDER).limit(MAXIMO_DE_NOMBRES).toList();
        return new RedDelMercado.VerCajero(IntStream.of(bolsa.monedasEncima()).boxed().toList(), bolsa.encima(), bolsa.saldo(), otros, nota,
                abre);
    }

    /** @param cantidad de dinero, o qué tier si es para partir */
    static Nota hacer(ServerPlayer jugador, Correo correo, Orden orden, long cantidad, String para) {
        if (cantidad < (orden == Orden.PARTIR || orden == Orden.JUNTAR ? 0 : 1)) {
            return new Nota("Escribe cuánto", false);
        }
        String motivo = switch (orden) {
            case DEPOSITAR -> Caja.hacer(jugador, new Movimiento("depósito", CON, Dinero.numero(cantidad), 0), bolsa ->
                    !bolsa.cobrarDeLoQueLleva(cantidad) ? "No llevas tantas monedas" : bolsa.moverSaldo(cantidad) ? null : "Tu cuenta está llena");
            case RETIRAR -> Caja.hacer(jugador, new Movimiento("retiro", CON, Dinero.numero(cantidad), 0), bolsa ->
                    !bolsa.moverSaldo(-cantidad) ? "En tu cuenta no hay tanto" : bolsa.darMonedas(cantidad) > 0 ? Caja.SIN_ESPACIO : null);
            case JUNTAR -> juntar(jugador);
            case PARTIR -> partir(jugador, (int) Math.min(cantidad, Monedas.TIERS));
            case MANDAR -> correo.mandar(jugador, para, cantidad);
        };
        if (motivo != null) {
            return new Nota(motivo, false);
        }
        return new Nota(switch (orden) {
            case DEPOSITAR -> "Depositaste " + Dinero.texto(cantidad);
            case RETIRAR -> "Retiraste " + Dinero.texto(cantidad);
            case JUNTAR, PARTIR -> "Cambio hecho";
            case MANDAR -> "Mandaste " + Dinero.texto(cantidad) + " a " + para.strip();
        }, true);
    }

    private static String juntar(ServerPlayer jugador) {
        return Caja.hacer(jugador, new Movimiento("cambio", CON, "juntar", 0), bolsa -> {
            long todo = bolsa.encima();
            int[] lleva = bolsa.monedasEncima();
            for (int i = 0; i < Monedas.TIERS; i++) {
                bolsa.quitarMonedas(i, lleva[i]);
            }
            return todo == 0 ? "No llevas monedas" : bolsa.darMonedas(todo) > 0 ? Caja.SIN_ESPACIO : null;
        });
    }

    private static String partir(ServerPlayer jugador, int tier) {
        if (tier < 1 || tier >= Monedas.TIERS) {
            return "Esa ya no se puede partir";
        }
        int cuantas = Math.toIntExact(Dinero.monedas().valor(tier) / Dinero.monedas().valor(tier - 1));
        return Caja.hacer(jugador, new Movimiento("cambio", CON, "partir tier " + (tier + 1), 0), bolsa ->
                !bolsa.quitarMonedas(tier, 1) ? "No llevas de esas"
                        : bolsa.meter(Dinero.moneda(tier - 1).getDefaultInstance(), cuantas) > 0 ? Caja.SIN_ESPACIO : null);
    }
}
