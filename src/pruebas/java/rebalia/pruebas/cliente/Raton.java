package rebalia.pruebas.cliente;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;

/** Usa la ventana abierta como lo haría alguien: haciendo clic en lo que se lee y escribiendo. */
final class Raton {
    private Raton() {
    }

    /**
     * «Guardar», «2:Abrir» para el segundo que diga eso, «#*» para lo que empiece así, o «@120,45» para un lugar de la
     * pantalla.
     */
    static void clic(Minecraft juego, String donde) {
        Screen ventana = juego.screen;
        if (ventana == null) {
            throw new IllegalStateException("No hay ninguna ventana donde hacer clic en «" + donde + "»");
        }
        double x;
        double y;
        if (donde.startsWith("@")) {
            String[] partes = donde.substring(1).split(",");
            x = Double.parseDouble(partes[0]);
            y = Double.parseDouble(partes[1]);
        } else {
            int cual = donde.matches("\\d:.*") ? donde.charAt(0) - '0' : 1;
            String texto = donde.matches("\\d:.*") ? donde.substring(2) : donde;
            List<AbstractWidget> hay = new ArrayList<>();
            juntar(ventana, hay);
            AbstractWidget pieza = hay.stream().filter(una -> una.active && dice(una.getMessage().getString(), texto))
                    .skip(cual - 1).findFirst().orElseThrow(() -> new IllegalStateException("No hay «" + donde + "» entre "
                            + hay.stream().map(una -> una.getMessage().getString()).toList()));
            if (!pieza.visible) {
                // Está más abajo en su panel: al enfocarla se desplaza hasta ella.
                enfocar(ventana, pieza);
            }
            x = pieza.getX() + pieza.getWidth() / 2.0;
            y = pieza.getY() + pieza.getHeight() / 2.0;
        }
        ventana.mouseClicked(x, y, 0);
        ventana.mouseReleased(x, y, 0);
    }

    /** Sin pantalla de verdad, mover el cursor del sistema no hace nada: se cambia donde el juego lo recuerda. */
    static void dejar(Minecraft juego, String donde) {
        String[] lugar = donde.split(",");
        double escala = juego.getWindow().getGuiScale();
        try {
            for (int i = 0; i < 2; i++) {
                var campo = MouseHandler.class.getDeclaredField(i == 0 ? "xpos" : "ypos");
                campo.setAccessible(true);
                campo.setDouble(juego.mouseHandler, Double.parseDouble(lugar[i]) * escala);
            }
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(error);
        }
    }

    private static boolean dice(String esto, String buscado) {
        return buscado.endsWith("*") ? esto.startsWith(buscado.substring(0, buscado.length() - 1)) : esto.equals(buscado);
    }

    /** Escribe donde está el cursor. Con «!» al principio, antes borra lo que había. */
    static void escribir(Screen ventana, String texto) {
        if (texto.startsWith("!")) {
            for (int i = 0; i < 200; i++) {
                ventana.keyPressed(259, 0, 0);
                ventana.keyPressed(261, 0, 0);
            }
        }
        texto.substring(texto.startsWith("!") ? 1 : 0).chars().forEach(letra -> ventana.charTyped((char) letra, 0));
    }

    static void rueda(Screen ventana, String donde) {
        String[] partes = donde.split("[ ,]");
        ventana.mouseScrolled(Double.parseDouble(partes[0]), Double.parseDouble(partes[1]), 0, Double.parseDouble(partes[2]));
    }

    private static void juntar(ContainerEventHandler donde, List<AbstractWidget> hay) {
        for (GuiEventListener uno : donde.children()) {
            if (uno instanceof AbstractWidget pieza) {
                hay.add(pieza);
            }
            if (uno instanceof ContainerEventHandler otro) {
                juntar(otro, hay);
            }
        }
    }

    private static void enfocar(ContainerEventHandler donde, AbstractWidget pieza) {
        for (GuiEventListener uno : donde.children()) {
            if (uno == pieza) {
                donde.setFocused(pieza);
            } else if (uno instanceof ContainerEventHandler otro) {
                enfocar(otro, pieza);
            }
        }
    }
}
