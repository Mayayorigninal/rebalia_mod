package rebalia.mod.cliente.editor;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.entidad.NpcEntity;

/** Una cuadrícula donde el mismo NPC se prueba cada cosa que se puede escoger. */
final class Galeria<T> extends AbstractWidget {
    /** @param altura la parte del cuerpo que queda en el centro, de 0 a 1 */
    enum Encuadre {
        ENTERO(30, 52, 23, 0.5f), CABEZA(32, 36, 38, 0.87f), CARA(32, 28, 44, 0.89f);

        private final int ancho;
        private final int alto;
        private final float tamano;
        private final float altura;

        Encuadre(int ancho, int alto, float tamano, float altura) {
            this.ancho = ancho;
            this.alto = alto;
            this.tamano = tamano;
            this.altura = altura;
        }
    }

    private final Panel panel;
    private final Encuadre encuadre;
    private final List<T> cosas;
    private final T elegida;
    private final Function<T, Apariencia> puesta;
    private final Function<T, String> nombre;
    private final Consumer<T> alEscoger;
    private NpcEntity npc;

    /** @param panel donde va: solo se dibuja lo que se alcanza a ver */
    Galeria(Panel panel, Encuadre encuadre, List<T> cosas, T elegida, Function<T, Apariencia> puesta, Function<T, String> nombre,
            Consumer<T> alEscoger) {
        super(0, 0, panel.libre(), 0, CommonComponents.EMPTY);
        this.panel = panel;
        this.encuadre = encuadre;
        this.cosas = cosas;
        this.elegida = elegida;
        this.puesta = puesta;
        this.nombre = nombre;
        this.alEscoger = alEscoger;
        height = (cosas.size() + columnas() - 1) / columnas() * (encuadre.alto + 2);
    }

    private int columnas() {
        return Math.max(1, (width + 2) / (encuadre.ancho + 2));
    }

    /** Las celdas se estiran un poco para llenar el renglón. */
    private int anchoDeCelda() {
        return (width + 2) / columnas() - 2;
    }

    private int en(double x, double y) {
        int columna = (int) (x - getX()) / (anchoDeCelda() + 2);
        int cual = (int) (y - getY()) / (encuadre.alto + 2) * columnas() + columna;
        return x >= getX() && y >= getY() && columna < columnas() && cual < cosas.size() ? cual : -1;
    }

    @Override
    public void onClick(double x, double y) {
        int cual = en(x, y);
        if (cual >= 0) {
            alEscoger.accept(cosas.get(cual));
        }
    }

    @Override
    protected void renderWidget(GuiGraphics dibujo, int ratonX, int ratonY, float parcial) {
        int bajoElRaton = isHovered() ? en(ratonX, ratonY) : -1;
        int ancho = anchoDeCelda();
        for (int i = 0; i < cosas.size(); i++) {
            int x = getX() + i % columnas() * (ancho + 2);
            int y = getY() + i / columnas() * (encuadre.alto + 2);
            if (y + encuadre.alto < panel.getY() || y > panel.getY() + panel.getHeight()) {
                continue;
            }
            T cosa = cosas.get(i);
            boolean esLaElegida = cosa.equals(elegida);
            Estilo.caja(dibujo, x, y, ancho, encuadre.alto, esLaElegida ? 0xff_4a3a28 : i == bajoElRaton ? 0xff_3a2d21 : Estilo.FONDO_DE_CAMPO,
                    esLaElegida ? Estilo.DORADO : i == bajoElRaton ? Estilo.TENUE : 0xff_43352a);
            Apariencia suya = puesta.apply(cosa);
            if (npc == null) {
                npc = NpcEntity.deAdorno(Minecraft.getInstance().level, suya);
            } else {
                npc.posar(suya);
            }
            // Del mismo tamaño sea niño o adulto.
            float tamano = encuadre.tamano * 2 / npc.getBbHeight();
            dibujo.enableScissor(x + 1, y + 1, x + ancho - 1, y + encuadre.alto - 1);
            Maniqui.dibujar(dibujo, npc, x + ancho / 2f, y + encuadre.alto / 2f, tamano, encuadre.altura, 20);
            dibujo.disableScissor();
        }
        if (bajoElRaton >= 0 && Minecraft.getInstance().screen != null) {
            Minecraft.getInstance().screen.setTooltipForNextRenderPass(Component.literal(nombre.apply(cosas.get(bajoElRaton))));
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrador) {
        // Lo que hay aquí solo se entiende viéndolo; cada cosa también se puede escribir por su nombre en «Texto».
    }
}
