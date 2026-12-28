package rebalia.mod.cliente;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import rebalia.mod.charla.Red;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.cliente.piezas.Marco;

/**
 * Columna lateral siempre visible de acciones sociales enviadas en {@link Red.Mostrar#acciones()}.
 * Pegada al borde izquierdo (o derecho si el jugador intercambió los lados) para dejar el centro libre.
 */
final class MenuDeAcciones {
    private static final Marco NORMAL = new Marco("opcion");
    private static final Marco ELEGIDA = new Marco("opcion_elegida");
    private static final Marco BLOQUEADA = new Marco("opcion_bloqueada");

    private static final String[] NOMBRES_GRUPO = {"Hablar", "Cariño", "Familia", "Enemigo", "Hacer"};
    private static final int[] COLORES_GRUPO = {0xff_d9c4a3, 0xff_e87a8c, 0xff_8bc47a, 0xff_e07a5c, 0xff_8cb8d9};

    private static final int ALTO_CABECERA = 11;
    private static final int ALTO_FILA = 14;
    private static final int MARGEN = 4;
    private static final int ICONO = 9;
    private static final int COLOR_BLOQUEADA = 0xff_857a6c;

    private record Fila(boolean cabecera, int grupo, Red.Accion accion, int y, int alto) {
    }

    private final IntConsumer alElegir;
    private List<Red.Accion> acciones = List.of();
    private final List<Fila> filas = new ArrayList<>();
    private boolean visible;
    private int desplazo;
    private int contenidoAlto;

    private int panelX;
    private int panelY;
    private int panelAncho;
    private int panelAlto;

    MenuDeAcciones(IntConsumer alElegir) {
        this.alElegir = alElegir;
    }

    void actualizar(List<Red.Accion> nuevas) {
        acciones = nuevas == null ? List.of() : List.copyOf(nuevas);
        rearmarFilas();
    }

    boolean visible() {
        return visible && !acciones.isEmpty();
    }

    int anchoOcupado() {
        return visible() ? panelAncho + 8 : 0;
    }

    void colocar(boolean mostrar, boolean aLaDerecha, int anchoPantalla, int arribaDialogo) {
        visible = mostrar && !acciones.isEmpty();
        if (!visible) {
            return;
        }
        panelAncho = Math.clamp(anchoPantalla / 4, 102, 134);
        panelX = aLaDerecha ? anchoPantalla - panelAncho - 4 : 4;
        panelY = 6;
        int maxAlto = Math.max(44, arribaDialogo - 10);
        panelAlto = Math.min(maxAlto, Math.max(30, contenidoAlto + MARGEN * 2));
        desplazo = Math.clamp(desplazo, 0, maxDesplazo());
    }

    private void rearmarFilas() {
        filas.clear();
        Map<Integer, List<Red.Accion>> porGrupo = new LinkedHashMap<>();
        for (int g = 0; g < NOMBRES_GRUPO.length; g++) {
            porGrupo.put(g, new ArrayList<>());
        }
        for (Red.Accion accion : acciones) {
            int g = Math.clamp(accion.grupo(), 0, NOMBRES_GRUPO.length - 1);
            porGrupo.get(g).add(accion);
        }
        int y = 0;
        for (var entry : porGrupo.entrySet()) {
            List<Red.Accion> lista = entry.getValue();
            if (lista.isEmpty()) {
                continue;
            }
            if (y > 0) {
                y += 2;
            }
            filas.add(new Fila(true, entry.getKey(), null, y, ALTO_CABECERA));
            y += ALTO_CABECERA;
            for (Red.Accion accion : lista) {
                filas.add(new Fila(false, entry.getKey(), accion, y, ALTO_FILA + 1));
                y += ALTO_FILA + 1;
            }
        }
        contenidoAlto = y;
        desplazo = Math.clamp(desplazo, 0, maxDesplazo());
    }

    private int maxDesplazo() {
        return Math.max(0, contenidoAlto - Math.max(1, panelAlto - MARGEN * 2));
    }

    private boolean sobrePanel(double x, double y) {
        return visible() && x >= panelX && x < panelX + panelAncho && y >= panelY && y < panelY + panelAlto;
    }

    private Red.Accion accionEn(double ratonX, double ratonY) {
        if (!sobrePanel(ratonX, ratonY)) {
            return null;
        }
        int relX = (int) ratonX - (panelX + MARGEN);
        int relY = (int) ratonY - (panelY + MARGEN) + desplazo;
        if (relX < 0 || relX >= panelAncho - MARGEN * 2 || ratonY < panelY + MARGEN || ratonY >= panelY + panelAlto - MARGEN) {
            return null;
        }
        for (Fila fila : filas) {
            if (!fila.cabecera && relY >= fila.y && relY < fila.y + ALTO_FILA) {
                return fila.accion;
            }
        }
        return null;
    }

    boolean mouseClicked(double x, double y) {
        if (!sobrePanel(x, y)) {
            return false;
        }
        Red.Accion elegida = accionEn(x, y);
        if (elegida != null && elegida.motivo().isEmpty()) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
            alElegir.accept(elegida.numero());
        }
        return true;
    }

    boolean mouseScrolled(double x, double y, double deAlto) {
        if (!sobrePanel(x, y)) {
            return false;
        }
        desplazo = Math.clamp(desplazo - (int) (deAlto * 14), 0, maxDesplazo());
        return true;
    }

    void dibujar(GuiGraphics dibujo, Font font, int ratonX, int ratonY) {
        if (!visible()) {
            return;
        }
        Marco.PANEL.dibujar(dibujo, panelX, panelY, panelAncho, panelAlto);
        int innerX = panelX + MARGEN;
        int innerY = panelY + MARGEN;
        int innerW = panelAncho - MARGEN * 2 - (maxDesplazo() > 0 ? 4 : 0);
        int innerH = panelAlto - MARGEN * 2;
        Red.Accion bajoRaton = accionEn(ratonX, ratonY);

        dibujo.enableScissor(innerX, innerY, innerX + innerW, innerY + innerH);
        for (Fila fila : filas) {
            int fy = innerY + fila.y - desplazo;
            if (fy + fila.alto < innerY || fy > innerY + innerH) {
                continue;
            }
            if (fila.cabecera) {
                int color = COLORES_GRUPO[fila.grupo];
                String titulo = NOMBRES_GRUPO[fila.grupo];
                dibujo.drawString(font, titulo, innerX + 2, fy + 1, color, false);
                dibujo.fill(innerX + font.width(titulo) + 4, fy + 5, innerX + innerW - 1, fy + 6, (color & 0x00ffffff) | 0x55_000000);
                continue;
            }
            Red.Accion accion = fila.accion;
            boolean bloqueada = accion.motivo().isPresent();
            boolean hover = !bloqueada && accion == bajoRaton;
            (bloqueada ? BLOQUEADA : hover ? ELEGIDA : NORMAL).dibujar(dibujo, innerX, fy, innerW, ALTO_FILA);
            int colorIcono = bloqueada ? COLOR_BLOQUEADA : COLORES_GRUPO[fila.grupo];
            dibujarIcono(dibujo, accion.id(), fila.grupo, innerX + 3, fy + (ALTO_FILA - ICONO) / 2, colorIcono);
            int maxTexto = innerW - ICONO - 10;
            dibujo.drawString(font, Estilo.recortar(font, accion.nombre().getString(), maxTexto), innerX + ICONO + 6,
                    fy + (ALTO_FILA - 8) / 2, bloqueada ? COLOR_BLOQUEADA : hover ? 0xff_ffffff : Estilo.TEXTO, false);
        }
        dibujo.disableScissor();

        int maxD = maxDesplazo();
        if (maxD > 0) {
            int trackX = panelX + panelAncho - 5;
            int thumbH = Math.max(12, innerH * innerH / contenidoAlto);
            int thumbY = innerY + (innerH - thumbH) * desplazo / maxD;
            dibujo.fill(trackX, innerY, trackX + 2, innerY + innerH, 0x55_000000);
            dibujo.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, Estilo.DORADO);
        }

        if (bajoRaton != null && bajoRaton.motivo().isPresent()) {
            Component motivo = bajoRaton.motivo().get().copy().withStyle(ChatFormatting.ITALIC);
            dibujo.renderTooltip(font, font.split(motivo, 170), ratonX, ratonY);
        }
    }

    private static void dibujarIcono(GuiGraphics dibujo, String id, int grupo, int x, int y, int color) {
        String[] pixeles = patronPorId(id);
        if (pixeles == null) {
            pixeles = patronPorGrupo(grupo);
        }
        for (int py = 0; py < pixeles.length; py++) {
            String row = pixeles[py];
            for (int desde = row.indexOf('X'); desde >= 0; ) {
                int hasta = desde;
                while (hasta < row.length() && row.charAt(hasta) == 'X') {
                    hasta++;
                }
                dibujo.fill(x + desde, y + py, x + hasta, y + py + 1, color);
                desde = row.indexOf('X', hasta);
            }
        }
    }

    private static String[] patronPorId(String id) {
        return switch (id) {
            case "platicar" -> new String[] {".XXXXXXX.", "X.......X", "X.X.X.X.X", "X.......X", ".XXXXXXX.", "...XX....", "..X......", ".........", "........."};
            case "halagar" -> new String[] {"....X....", "....X....", "..X.X.X..", "...XXX...", "XXXXXXXXX", "...XXX...", "..X.X.X..", "....X....", "....X...."};
            case "chiste" -> new String[] {"..XXXXX..", ".X.....X.", "X.X...X.X", "X.......X", "X.XXXXX.X", "X..XXX..X", ".X.....X.", "..XXXXX..", "........."};
            case "historia" -> new String[] {".XXXXXXX.", ".X.....X.", ".X.XXX.X.", ".X.....X.", ".X.XXX.X.", ".X.....X.", ".X.XX..X.", ".XXXXXXX.", "........."};
            case "consolar" -> new String[] {".........", ".X.....X.", "X.XX.XX.X", "X..XXX..X", "X...X...X", ".X.....X.", "..X...X..", "...XXX...", "........."};
            case "abrazar" -> new String[] {"..X...X..", ".X.X.X.X.", ".X..X..X.", ".XX...XX.", "..XXXXX..", "..X...X..", "..XXXXX..", ".........", "........."};
            case "coquetear" -> new String[] {".XX...XX.", "XXXX.XXXX", "XXXXXXXXX", ".XXXXXXX.", "..XXXXX..", "...XXX...", "....X....", ".........", "........."};
            case "besar" -> new String[] {".........", "..XX.XX..", ".XXXXXXX.", "XXXXXXXXX", ".XX.X.XX.", "..XX.XX..", ".........", ".........", "........."};
            case "tener_hijo" -> new String[] {"...XXX...", "..X...X..", "..X.X.X..", "...XXX...", ".XX...XX.", "X.XXXXX.X", ".X..X..X.", "..XXXXX..", "........."};
            case "casarse" -> new String[] {"...XXX...", "....X....", "..XXXXX..", ".X.....X.", ".X.....X.", ".X.....X.", "..XXXXX..", ".........", "........."};
            case "paces" -> new String[] {"...X.X...", "..XX.XX..", ".XXXXXXX.", "XXXXXXXXX", ".X.XXX.X.", "..X...X..", ".........", ".........", "........."};
            case "insultar" -> new String[] {"X...X...X", ".X.XXX.X.", "....X....", "...X.X...", "..X...X..", "X.X...X.X", ".X.....X.", ".........", "........."};
            case "amenazar" -> new String[] {".......XX", "......XX.", ".....XX..", "X...XX...", ".X.XX....", "..XX.....", ".X.X.....", "X...X....", "........."};
            default -> null;
        };
    }

    private static String[] patronPorGrupo(int grupo) {
        return switch (grupo) {
            case 0 -> new String[] {".XXXXXXX.", "X.......X", "X.......X", "X.XXXXX.X", ".XXXXXXX.", "..XX.....", ".X.......", ".........", "........."};
            case 1 -> new String[] {".XX...XX.", "XXXX.XXXX", "XXXXXXXXX", ".XXXXXXX.", "..XXXXX..", "...XXX...", "....X....", ".........", "........."};
            case 2 -> new String[] {"....X....", "...XXX...", "..XXXXX..", ".XXXXXXX.", ".X..X..X.", ".X.XXX.X.", ".XXXXXXX.", ".........", "........."};
            case 3 -> new String[] {"..XXXXX..", ".X.....X.", "X.X...X.X", "X.......X", "X..XXX..X", "X.X...X.X", ".X.....X.", "..XXXXX..", "........."};
            default -> new String[] {"...XXX...", "..X...X..", ".X..X..X.", ".X.XXX.X.", ".X..X..X.", "..X...X..", "...XXX...", ".........", "........."};
        };
    }
}
