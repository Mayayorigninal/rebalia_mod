package rebalia.pruebas;

import java.util.List;
import java.util.Random;
import net.minecraft.world.item.Items;
import rebalia.mod.RebaliaMod;
import rebalia.mod.mercado.Caja;
import rebalia.mod.mercado.RedDelMercado;
import rebalia.mod.mercado.RedDelMercado.Orden;

/**
 * «/banco dinero»: los jugadores falsos compran, venden, cambian y se mandan dinero sin parar, para apagar el servidor
 * de golpe a la mitad. Usa la tienda «banco», que vende y compra pan al mismo precio, así que la suma nunca cambia.
 */
final class BancoDeDinero {
    static final String TIENDA = "banco";
    private static final int PRECIO = 3;
    private final Random azar = new Random();
    private int hechos;

    void tick(List<JugadorFalso> jugadores) {
        var quienAtiende = RebaliaMod.poblacion().vecinos().iterator().next();
        for (JugadorFalso jugador : jugadores) {
            boolean enTienda = azar.nextBoolean();
            RebaliaMod.mercado().abrir(jugador, quienAtiende, enTienda ? TIENDA : "cajero", true);
            for (int i = 0; i < 5; i++) {
                hechos++;
                if (enTienda) {
                    String clave = (azar.nextBoolean() ? "vende" : "compra") + " 1 minecraft:bread";
                    RebaliaMod.mercado().tratar(jugador, new RedDelMercado.Tratar(clave, 1 + azar.nextInt(40), PRECIO));
                } else {
                    String para = "Falso" + azar.nextInt(jugadores.size());
                    RebaliaMod.mercado().usarCajero(jugador, new RedDelMercado.UsarCajero(azar.nextInt(Orden.values().length),
                            azar.nextInt(azar.nextBoolean() ? 5 : 300), para));
                }
            }
        }
        if (azar.nextInt(60) == 0) {
            // Como el autoguardado, que escribe a todos sin que ellos hagan nada.
            RebaliaMod.poblacion().servidor().getPlayerList().saveAll();
        }
    }

    /** Lo que tienen entre todos, contando su pan como dinero. */
    static long total(List<JugadorFalso> jugadores) {
        return jugadores.stream().mapToLong(uno -> Caja.tiene(uno) + (long) PRECIO * uno.getInventory().countItem(Items.BREAD)).sum();
    }

    int hechos() {
        return hechos;
    }
}
