package rebalia.mod.celular;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** El celular de cada quien. A quien arma el pueblo le sirve además de herramienta, en su modo edición. */
public final class ObjetoCelular extends Item {
    public ObjetoCelular() {
        super(new Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level nivel, Player jugador, InteractionHand mano) {
        if (jugador instanceof ServerPlayer enElServidor) {
            Celular.abrir(enElServidor);
        }
        return InteractionResultHolder.sidedSuccess(jugador.getItemInHand(mano), nivel.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack objeto, TooltipContext contexto, List<Component> renglones, TooltipFlag detalle) {
        renglones.add(Component.literal("Clic derecho para prenderlo").withStyle(ChatFormatting.GRAY));
    }
}
