package rebalia.mod.mercado;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import rebalia.mod.Ajustes;
import rebalia.mod.charla.Objetos;
import rebalia.mod.dinero.Existencias;
import rebalia.mod.dinero.Renglon;
import rebalia.mod.dinero.Tienda;

/** Comprar y vender en la tienda de un NPC. Aquí se comprueba todo lo que pida la computadora del jugador. */
public final class Tratos {
    /** Cuántas veces se puede comprar o vender lo mismo con un clic. */
    static final int MAXIMO = 999;

    private final Existencias existencias;
    /** Los objetos ya leídos. Se tira al recargar los archivos. */
    private final Map<String, ItemStack> muestras = new HashMap<>();

    Tratos(Existencias existencias) {
        this.existencias = existencias;
    }

    Existencias existencias() {
        return existencias;
    }

    void olvidarMuestras() {
        muestras.clear();
    }

    /** Uno de esos objetos, o vacío si no existe. */
    ItemStack muestra(ServerPlayer jugador, Renglon renglon) {
        return muestras.computeIfAbsent(renglon.objeto(), texto -> {
            ItemStack leido = Objetos.leer(texto, jugador.registryAccess());
            return leido == null || Dinero.tier(leido) >= 0 ? ItemStack.EMPTY : leido;
        });
    }

    private static Predicate<ItemStack> comoEse(ItemStack muestra, Renglon renglon) {
        if (!renglon.cualquiera()) {
            return uno -> ItemStack.isSameItemSameComponents(uno, muestra);
        }
        // Una caja o una bolsa con cosas dentro no se vende: se perdería lo de dentro.
        return uno -> uno.is(muestra.getItem())
                && uno.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyStream().findAny().isEmpty()
                && uno.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY).isEmpty();
    }

    /** Lo más que esa tienda le paga a cada jugador por día. */
    public static Caja.Tope tope(Tienda tienda) {
        return new Caja.Tope(tienda.id(), tienda.tope() == null ? Ajustes.TOPE_POR_TIENDA.get() : tienda.tope());
    }

    /** Cuántas veces puede hacer ese trato ahora, sin contar si le cabe. */
    int puede(ServerPlayer jugador, Bolsa bolsa, Tienda tienda, Renglon renglon) {
        int quedan = existencias.quedan(tienda.id(), renglon, Mercado.dia(jugador.server));
        long veces = quedan == Renglon.SIN_LIMITE ? MAXIMO : quedan;
        ItemStack muestra = muestra(jugador, renglon);
        if (muestra.isEmpty()) {
            return 0;
        }
        veces = renglon.seVende() ? Math.min(veces, bolsa.total() / renglon.precio())
                : Math.min(Math.min(veces, bolsa.cuantos(comoEse(muestra, renglon)) / renglon.cantidad()),
                Caja.queda(jugador, tope(tienda)) / renglon.precio());
        return (int) Math.min(veces, MAXIMO);
    }

    /** @return por qué no se pudo, o null si se hizo */
    String hacer(ServerPlayer jugador, Tienda tienda, Renglon renglon, int veces) {
        ItemStack muestra = muestra(jugador, renglon);
        if (muestra.isEmpty() || veces < 1 || veces > MAXIMO) {
            return "Eso no se puede";
        }
        long hoy = Mercado.dia(jugador.server);
        int quedan = existencias.quedan(tienda.id(), renglon, hoy);
        if (quedan != Renglon.SIN_LIMITE && quedan < veces) {
            return quedan > 0 ? "Solo se puede " + quedan + (quedan == 1 ? " vez" : " veces") + " más"
                    : renglon.seVende() ? "Se acabó" : "Ya no compra más por hoy";
        }
        int cuantos = renglon.cantidad() * veces;
        long dinero = renglon.precio() * veces;
        String detalle = cuantos + " " + renglon.objeto();
        String motivo = renglon.seVende() ? comprar(jugador, tienda, muestra, cuantos, dinero, detalle)
                : vender(jugador, tienda, comoEse(muestra, renglon), cuantos, dinero, detalle);
        if (motivo == null) {
            existencias.gastar(tienda.id(), renglon, veces, hoy);
        }
        return motivo;
    }

    private static String comprar(ServerPlayer jugador, Tienda tienda, ItemStack muestra, int cuantos, long dinero, String detalle) {
        return Caja.hacer(jugador, new Caja.Movimiento("compra", tienda.id(), detalle, -dinero), bolsa ->
                !bolsa.cobrar(dinero) ? Caja.NO_LE_ALCANZA : bolsa.meter(muestra, cuantos) > 0 ? Caja.SIN_ESPACIO : null);
    }

    private static String vender(ServerPlayer jugador, Tienda tienda, Predicate<ItemStack> cuales, int cuantos, long dinero, String detalle) {
        return Caja.hacer(jugador, new Caja.Movimiento("venta", tienda.id(), detalle, dinero, tope(tienda)), bolsa -> {
            if (!bolsa.quitar(cuales, cuantos)) {
                return "No llevas tantos";
            }
            bolsa.pagar(dinero);
            return null;
        });
    }
}
