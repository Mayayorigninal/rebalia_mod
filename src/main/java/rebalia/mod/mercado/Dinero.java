package rebalia.mod.mercado;

import com.mojang.logging.LogUtils;
import java.util.List;
import java.util.Locale;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import rebalia.mod.Ajustes;
import rebalia.mod.Registros;
import rebalia.mod.dinero.Monedas;

/** Las monedas de este servidor: cuánto valen, cómo se llaman y qué objeto es cada una. */
public final class Dinero {
    private static final Logger REGISTRO = LogUtils.getLogger();
    private static List<? extends Integer> escritos;
    private static Monedas monedas = Monedas.DE_FABRICA;

    private Dinero() {
    }

    /** Lo que vale cada una según los ajustes. */
    public static Monedas monedas() {
        List<? extends Integer> ahora = Ajustes.VALORES.get();
        if (!ahora.equals(escritos)) {
            escritos = List.copyOf(ahora);
            String malo = Monedas.queTienenDeMalo(escritos);
            if (malo != null) {
                REGISTRO.error("En ajustes.toml, «dinero.valores» no sirve: {}. Se usa [1, 10, 100, 1000]", malo);
            }
            monedas = malo == null ? new Monedas(escritos) : Monedas.DE_FABRICA;
        }
        return monedas;
    }

    /** «1,200 monedas». */
    public static String texto(long cantidad) {
        return numero(cantidad) + " " + (cantidad == 1 ? Ajustes.NOMBRE_DE_UNA.get() : Ajustes.NOMBRE_DE_VARIAS.get());
    }

    public static String numero(long cantidad) {
        return String.format(Locale.ROOT, "%,d", cantidad);
    }

    public static Item moneda(int tier) {
        return Registros.MONEDAS.get(tier).get();
    }

    /** Qué tier es, o -1 si no es una moneda. */
    public static int tier(ItemStack objeto) {
        return objeto.getItem() instanceof Moneda moneda ? moneda.tier() : -1;
    }
}
