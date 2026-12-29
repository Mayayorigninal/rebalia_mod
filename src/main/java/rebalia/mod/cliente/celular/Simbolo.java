// Origen: Blockphone, common/src/main/java/dev/blockphone/api/client/PhoneIcon.java
package rebalia.mod.cliente.celular;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import rebalia.mod.RebaliaMod;

/** El cuadrito de una aplicación en la pantalla de inicio. */
@FunctionalInterface
public interface Simbolo {
    /** @param x la esquina de arriba a la izquierda */
    void dibujar(GuiGraphics dibujo, int x, int y, int tamano, boolean senalado);

    /** Un objeto de Minecraft sobre un color. */
    static Simbolo objeto(ItemLike cual, int fondo) {
        var objeto = new ItemStack(cual);
        return (dibujo, x, y, tamano, senalado) -> {
            Trazos.redondo(dibujo, x, y, x + tamano, y + tamano, tamano / 5, senalado ? Trazos.masClaro(fondo) : fondo);
            float escala = Nitidez.tamano(tamano * 0.7f / 16);
            dibujo.pose().pushPose();
            dibujo.pose().translate(Nitidez.lugar(x + (tamano - 16 * escala) / 2), Nitidez.lugar(y + (tamano - 16 * escala) / 2), 0);
            dibujo.pose().scale(escala, escala, 1);
            dibujo.renderItem(objeto, 0, 0);
            dibujo.pose().popPose();
        };
    }

    /** Un dibujo cuadrado de {@code textures/gui/celular/}, de {@code lado} puntos. */
    static Simbolo dibujado(String nombre, int lado) {
        var donde = ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, "textures/gui/celular/" + nombre + ".png");
        return (dibujo, x, y, tamano, senalado) -> {
            dibujo.blit(donde, x, y, tamano, tamano, 0, 0, lado, lado, lado, lado);
            if (senalado) {
                Trazos.redondo(dibujo, x, y, x + tamano, y + tamano, tamano / 5, 0x30FFFFFF);
            }
        };
    }
}
