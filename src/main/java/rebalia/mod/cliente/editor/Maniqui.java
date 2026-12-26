package rebalia.mod.cliente.editor;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.CommonComponents;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.entidad.NpcEntity;

/** El NPC como va quedando. Se gira arrastrándolo y se acerca con la rueda. */
final class Maniqui extends AbstractWidget {
    private final Supplier<Apariencia> apariencia;
    private NpcEntity npc;
    private float giro = 20;
    private float cerca = 1;
    /** Qué parte del cuerpo queda en el centro: 0 los pies, 1 la coronilla. */
    private float altura = 0.5f;

    Maniqui(int x, int y, int ancho, int alto, Supplier<Apariencia> apariencia) {
        super(x, y, ancho, alto, CommonComponents.EMPTY);
        this.apariencia = apariencia;
    }

    /** Acerca la vista a la cara, para elegir ojos y pelo. */
    void mirarLaCara(boolean si) {
        cerca = si ? 2 : 1;
        altura = si ? 0.86f : 0.5f;
    }

    void tick() {
        if (npc != null) {
            npc.tickCount++;
        }
    }

    @Override
    protected void renderWidget(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        Estilo.caja(dibujo, getX(), getY(), width, height, Estilo.FONDO_DEL_PANEL, 0xff_43352a);
        Apariencia actual = apariencia.get();
        if (actual == null) {
            return;
        }
        if (npc == null) {
            npc = NpcEntity.deAdorno(Minecraft.getInstance().level, actual);
        } else {
            npc.posar(actual);
        }
        dibujo.enableScissor(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1);
        // Un adulto de 2 bloques llena el alto; un niño se ve más chico a su lado, como en el mundo.
        float tamano = Math.min((height - 16) / 2.15f, width / 1.3f) * cerca;
        dibujar(dibujo, npc, getX() + width / 2f, getY() + height / 2f, tamano, altura, giro);
        dibujo.disableScissor();
    }

    /** Dibuja a uno de adorno con esa parte de su cuerpo en ese punto. */
    static void dibujar(GuiGraphics dibujo, NpcEntity npc, float x, float y, float tamano, float altura, float giro) {
        npc.yBodyRot = npc.yBodyRotO = npc.yHeadRot = npc.yHeadRotO = 180 + giro;
        npc.setYRot(180 + giro);
        npc.setXRot(0);
        var deFrente = new Quaternionf().rotateZ((float) Math.PI).rotateX(-0.1f);
        InventoryScreen.renderEntityInInventory(dibujo, x, y, tamano, new Vector3f(0, npc.getBbHeight() * altura, 0), deFrente, null, npc);
    }

    @Override
    protected void onDrag(double x, double y, double deLado, double deAlto) {
        giro -= (float) deLado * 2;
        if (cerca > 1) {
            altura = Math.clamp(altura + (float) deAlto / height, 0, 1);
        }
    }

    @Override
    public boolean mouseScrolled(double x, double y, double deLado, double deAlto) {
        cerca = Math.clamp(cerca * (float) Math.pow(1.15, deAlto), 1, 5);
        if (cerca == 1) {
            altura = 0.5f;
        }
        return true;
    }

    @Override
    public void playDownSound(SoundManager sonidos) {
        // Girarlo no es tocar un botón.
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrador) {
        // No dice nada: es solo un dibujo.
    }
}
