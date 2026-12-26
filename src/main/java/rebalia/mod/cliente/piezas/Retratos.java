package rebalia.mod.cliente.piezas;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.ResourceLocation;
import rebalia.mod.RebaliaMod;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.entidad.NpcEntity;

/** Los NPCs que se ven en el recuadro de una ventana, de la cintura para arriba. Cada ventana tiene los suyos. */
public final class Retratos {
    /** Lo que mide el recuadro en la ventana de diálogo. */
    public static final int LADO = 56;
    private static final ResourceLocation MARCO = ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, "dialogo/retrato");

    private final Map<Apariencia, NpcEntity> hechos = new HashMap<>();

    public void tick() {
        hechos.values().forEach(npc -> npc.tickCount++);
    }

    public void dibujar(GuiGraphics dibujo, Apariencia apariencia, int x, int y, int lado) {
        NpcEntity npc = hechos.computeIfAbsent(apariencia, cual -> NpcEntity.deAdorno(Minecraft.getInstance().level, cual));
        dibujo.blitSprite(MARCO, x, y, lado, lado);
        // Del mismo tamaño sea niño o adulto.
        float alto = npc.getBbHeight();
        InventoryScreen.renderEntityInInventoryFollowsAngle(dibujo, x + 2, y + 2, x + lado - 2, y + lado - 2,
                Math.round(85 * lado / LADO / alto), alto * 0.27f, -0.4f, 0, npc);
    }
}
