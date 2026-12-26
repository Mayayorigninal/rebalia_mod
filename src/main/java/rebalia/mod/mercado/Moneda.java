package rebalia.mod.mercado;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Una moneda que se lleva en la mano, se guarda en un cofre o se tira al suelo. */
public final class Moneda extends Item {
    private final int tier;

    /** @param tier desde 0, de la que vale menos a la que vale más */
    public Moneda(int tier) {
        super(new Properties());
        this.tier = tier;
    }

    public int tier() {
        return tier;
    }

    @Override
    public void appendHoverText(ItemStack objeto, TooltipContext contexto, List<Component> renglones, TooltipFlag detalle) {
        // Antes de entrar a un servidor todavía no se sabe cuánto valen.
        if (contexto.registries() != null) {
            long una = Dinero.monedas().valor(tier);
            renglones.add(Component.literal("Vale " + Dinero.numero(una)
                    + (objeto.getCount() > 1 ? ", y todas " + Dinero.numero(una * objeto.getCount()) : "")).withStyle(ChatFormatting.GRAY));
        }
    }
}
