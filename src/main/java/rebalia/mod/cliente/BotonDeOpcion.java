package rebalia.mod.cliente;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import rebalia.mod.RebaliaMod;
import rebalia.mod.charla.Red;

/** Algo que se le puede contestar a un NPC, con su número. Si está bloqueado, debajo dice por qué. */
final class BotonDeOpcion extends AbstractButton {
    private static final ResourceLocation NORMAL = marco("opcion");
    private static final ResourceLocation ELEGIDA = marco("opcion_elegida");
    private static final ResourceLocation BLOQUEADA = marco("opcion_bloqueada");
    private static final int MARGEN = 5;
    /** Lo que ocupa el número antes del texto. */
    private static final int SANGRIA = 11;

    private final Font letra;
    private final String tecla;
    private final List<FormattedCharSequence> renglones;
    private final List<FormattedCharSequence> motivo;
    private final Runnable alElegir;

    BotonDeOpcion(Font letra, int ancho, int tecla, Red.Opcion opcion, Runnable alElegir) {
        super(0, 0, ancho, 0, opcion.texto());
        this.letra = letra;
        this.tecla = Integer.toString(tecla);
        this.alElegir = alElegir;
        int libre = ancho - MARGEN * 2 - SANGRIA;
        renglones = letra.split(opcion.texto(), libre);
        motivo = opcion.motivo().map(por -> letra.split(por.copy().withStyle(ChatFormatting.ITALIC), libre)).orElse(List.of());
        height = (renglones.size() + motivo.size()) * letra.lineHeight + 7;
        active = opcion.motivo().isEmpty();
    }

    /** Lo que mide si todo cabe en un renglón. */
    static int anchoJusto(Font letra, Red.Opcion opcion) {
        int motivo = opcion.motivo().map(por -> letra.width(por.copy().withStyle(ChatFormatting.ITALIC))).orElse(0);
        return Math.max(letra.width(opcion.texto()), motivo) + MARGEN * 2 + SANGRIA + 4;
    }

    static ResourceLocation marco(String nombre) {
        return ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, "dialogo/" + nombre);
    }

    @Override
    public void onPress() {
        alElegir.run();
    }

    @Override
    protected void renderWidget(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        boolean elegida = active && isHoveredOrFocused();
        dibujo.blitSprite(!active ? BLOQUEADA : elegida ? ELEGIDA : NORMAL, getX(), getY(), width, height);
        int x = getX() + MARGEN;
        int y = getY() + 4;
        dibujo.drawString(letra, tecla, x, y, active ? 0xe0b05c : 0x5c5248, false);
        for (FormattedCharSequence renglon : renglones) {
            dibujo.drawString(letra, renglon, x + SANGRIA, y, !active ? 0x857a6c : elegida ? 0xffffff : 0xe8dfd0, false);
            y += letra.lineHeight;
        }
        for (FormattedCharSequence renglon : motivo) {
            dibujo.drawString(letra, renglon, x + SANGRIA, y, 0xb5705a, false);
            y += letra.lineHeight;
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrador) {
        defaultButtonNarrationText(narrador);
    }
}
