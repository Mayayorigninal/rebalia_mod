package rebalia.mod.mercado;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import rebalia.mod.Registros;
import rebalia.mod.dinero.Cuenta;
import rebalia.mod.dinero.Monedas;

/**
 * Una copia de lo que un jugador lleva encima y de su saldo, para ensayar un pago. Mientras se ensaya no cambia nada de
 * verdad; si todo sale bien, {@link Caja} lo pone en uso de un jalón.
 */
public final class Bolsa {
    /** Cabe en cualquier inventario, y evita contar monedas por millones. */
    private static final int PILAS = 64;

    private final Inventory inventario;
    private final Monedas monedas = Dinero.monedas();
    /** Los 36 lugares y la mano izquierda. La armadura no cuenta. */
    private final List<ItemStack> lugares = new ArrayList<>();
    private final int sinLaMano;
    private long saldo;
    /** El vuelto y lo que le pagan. Se entrega al final, cuando ya cupo lo demás. */
    private long porDar;

    Bolsa(ServerPlayer jugador) {
        inventario = jugador.getInventory();
        inventario.items.forEach(uno -> lugares.add(uno.copy()));
        sinLaMano = lugares.size();
        inventario.offhand.forEach(uno -> lugares.add(uno.copy()));
        saldo = jugador.getData(Registros.CUENTA).saldo();
    }

    public long saldo() {
        return saldo;
    }

    /** Cuántas monedas lleva encima de cada tier. */
    public int[] monedasEncima() {
        int[] cuantas = new int[Monedas.TIERS];
        for (ItemStack uno : lugares) {
            if (Dinero.tier(uno) >= 0) {
                cuantas[Dinero.tier(uno)] += uno.getCount();
            }
        }
        return cuantas;
    }

    public long encima() {
        return monedas.suma(monedasEncima());
    }

    /** Todo lo que tiene. */
    public long total() {
        return encima() + saldo + porDar;
    }

    // ---- Objetos ----

    int cuantos(Predicate<ItemStack> cuales) {
        return lugares.stream().filter(cuales).mapToInt(ItemStack::getCount).sum();
    }

    /** Devuelve false si no tiene tantos. */
    boolean quitar(Predicate<ItemStack> cuales, int cantidad) {
        int faltan = cantidad;
        for (ItemStack uno : lugares) {
            if (faltan > 0 && cuales.test(uno)) {
                int toma = Math.min(faltan, uno.getCount());
                uno.shrink(toma);
                faltan -= toma;
            }
        }
        return faltan == 0;
    }

    /** Lo guarda donde quepa, primero junto a lo que ya hay igual. Devuelve cuántos no cupieron. */
    int meter(ItemStack cual, int cantidad) {
        int faltan = cantidad;
        int porPila = Math.min(cual.getMaxStackSize(), inventario.getMaxStackSize());
        for (ItemStack uno : lugares) {
            if (faltan > 0 && ItemStack.isSameItemSameComponents(uno, cual) && uno.getCount() < porPila) {
                int cabe = Math.min(faltan, porPila - uno.getCount());
                uno.grow(cabe);
                faltan -= cabe;
            }
        }
        for (int i = 0; i < sinLaMano && faltan > 0; i++) {
            if (lugares.get(i).isEmpty()) {
                int cabe = Math.min(faltan, porPila);
                lugares.set(i, cual.copyWithCount(cabe));
                faltan -= cabe;
            }
        }
        return faltan;
    }

    // ---- Dinero ----

    /** Toma primero lo que lleva encima y después de su cuenta. Devuelve false si no le alcanza. */
    boolean cobrar(long precio) {
        long encima = encima();
        long deLaCuenta = Math.max(0, precio - encima);
        if (deLaCuenta > saldo) {
            return false;
        }
        saldo -= deLaCuenta;
        return cobrarDeLoQueLleva(precio - deLaCuenta);
    }

    /** Solo con monedas. Si no las trae justas, deja vuelto por dar. */
    boolean cobrarDeLoQueLleva(long precio) {
        Monedas.Cobro cobro = monedas.cobrar(monedasEncima(), precio);
        if (cobro == null) {
            return false;
        }
        for (int i = 0; i < Monedas.TIERS; i++) {
            quitarMonedas(i, cobro.quita()[i]);
        }
        porDar += cobro.vuelto();
        return true;
    }

    boolean quitarMonedas(int tier, int cuantas) {
        return quitar(uno -> Dinero.tier(uno) == tier, cuantas);
    }

    /** Se le entregará en monedas, y lo que no quepa irá a su cuenta. */
    void pagar(long cantidad) {
        porDar += cantidad;
    }

    /** Mueve su saldo. Devuelve false si quedaría debiendo o si la cuenta está llena. */
    public boolean moverSaldo(long cuanto) {
        long nuevo = saldo + cuanto;
        if (nuevo < 0 || nuevo > Cuenta.MAXIMO) {
            return false;
        }
        saldo = nuevo;
        return true;
    }

    /** Le da esa cantidad con las menos monedas que se pueda. Devuelve cuánto valen las que no cupieron. */
    long darMonedas(long cantidad) {
        long enMonedas = Math.min(cantidad, monedas.valor(Monedas.TIERS - 1) * 64 * PILAS);
        long sobra = cantidad - enMonedas;
        int[] cuantas = monedas.repartir(enMonedas);
        for (int i = Monedas.TIERS - 1; i >= 0; i--) {
            sobra += meter(new ItemStack(Dinero.moneda(i)), cuantas[i]) * monedas.valor(i);
        }
        return sobra;
    }

    // ---- Al final ----

    /** Entrega lo que se le debe. Devuelve false si ni en su cuenta cabe. */
    boolean entregarLoQueSeDebe() {
        long debe = porDar;
        porDar = 0;
        return moverSaldo(darMonedas(debe));
    }

    /** Deja el inventario y la cuenta de verdad como quedaron aquí. Nada de esto puede fallar. */
    void ponerEnUso(Cuenta cuenta) {
        for (int i = 0; i < lugares.size(); i++) {
            List<ItemStack> donde = i < sinLaMano ? inventario.items : inventario.offhand;
            int cual = i < sinLaMano ? i : i - sinLaMano;
            if (!ItemStack.matches(donde.get(cual), lugares.get(i))) {
                donde.set(cual, lugares.get(i));
            }
        }
        cuenta.poner(saldo);
        inventario.setChanged();
    }
}
