package rebalia.mod.cliente;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import rebalia.mod.charla.RedDeVecinos;
import rebalia.mod.cliente.piezas.Estilo;

/**
 * Panel lateral con los datos del vecino (estilo MCA): arriba, etiquetas oscuras apiladas (nombre, trabajo, humor,
 * personalidad); debajo, símbolos sueltos sin fondo que muestran sus datos al ponerles el ratón encima.
 */
final class PanelDeVecino {
    private static final int ALTO_ETIQUETA = 15;
    private static final int ICONO = 9;
    private static final int SIMBOLO = 14;
    private static final int ESPACIO_SIMBOLO = 4;
    private static final int FONDO_ETIQUETA = 0xd4_18110c;
    private static final int BORDE_ETIQUETA = 0xcc_5c4a35;

    private record Etiqueta(RedDeVecinos.Dato dato, String texto, int x, int y, int ancho, boolean esNombre) {
    }

    private record Simbolo(RedDeVecinos.Dato dato, int x, int y) {
    }

    private RedDeVecinos.DeQuien vecino;
    private final List<Etiqueta> etiquetas = new ArrayList<>();
    private final List<Simbolo> simbolos = new ArrayList<>();

    void actualizar(RedDeVecinos.DeQuien nuevo) {
        vecino = nuevo;
    }

    RedDeVecinos.DeQuien vecino() {
        return vecino;
    }

    /** @param hasta dónde empiezan las respuestas: si los símbolos no caben arriba de ellas, van junto al nombre */
    void colocar(Font font, boolean aLaDerecha, int anchoPantalla, int hasta) {
        etiquetas.clear();
        simbolos.clear();
        if (vecino == null) {
            return;
        }
        int topeAncho = Math.clamp(anchoPantalla / 3, 110, 156);
        int y = 6;

        String nombre = vecino.nombre();
        if (!nombre.isEmpty()) {
            int w = Math.min(topeAncho, font.width(nombre) + 12);
            int x = aLaDerecha ? anchoPantalla - w - 6 : 6;
            etiquetas.add(new Etiqueta(null, nombre, x, y, w, true));
            y += ALTO_ETIQUETA + 2;
        }

        List<RedDeVecinos.Dato> ocultos = new ArrayList<>();
        for (RedDeVecinos.Dato dato : vecino.datos()) {
            if (dato.siempre()) {
                int w = Math.min(topeAncho, font.width(dato.texto()) + ICONO + 14);
                int x = aLaDerecha ? anchoPantalla - w - 6 : 6;
                etiquetas.add(new Etiqueta(dato, dato.texto(), x, y, w, false));
                y += ALTO_ETIQUETA + 2;
            } else {
                ocultos.add(dato);
            }
        }

        if (!ocultos.isEmpty()) {
            y += 3;
            boolean juntoAlNombre = y + SIMBOLO > hasta && !etiquetas.isEmpty();
            int alLado = juntoAlNombre ? etiquetas.getFirst().ancho + 4 : 0;
            y = juntoAlNombre ? 6 : y;
            int porFila = juntoAlNombre ? ocultos.size() : Math.max(3, Math.min(ocultos.size(), topeAncho / (SIMBOLO + ESPACIO_SIMBOLO)));
            for (int i = 0; i < ocultos.size(); i++) {
                int col = i % porFila;
                int fila = i / porFila;
                int enEstaFila = Math.min(porFila, ocultos.size() - fila * porFila);
                int anchoFila = enEstaFila * SIMBOLO + (enEstaFila - 1) * ESPACIO_SIMBOLO;
                int inicioX = aLaDerecha ? anchoPantalla - anchoFila - 6 - alLado : 6 + alLado;
                int sx = inicioX + col * (SIMBOLO + ESPACIO_SIMBOLO);
                int sy = y + fila * (SIMBOLO + ESPACIO_SIMBOLO);
                simbolos.add(new Simbolo(ocultos.get(i), sx, sy));
            }
        }
    }

    void dibujar(GuiGraphics dibujo, Font font, int ratonX, int ratonY) {
        if (vecino == null) {
            return;
        }
        RedDeVecinos.Dato bajoRaton = null;

        for (Etiqueta et : etiquetas) {
            boolean hover = ratonX >= et.x && ratonX < et.x + et.ancho && ratonY >= et.y && ratonY < et.y + ALTO_ETIQUETA;
            int borde = hover && et.dato != null && !et.dato.detalle().isEmpty() ? Estilo.DORADO : BORDE_ETIQUETA;
            Estilo.caja(dibujo, et.x, et.y, et.ancho, ALTO_ETIQUETA, FONDO_ETIQUETA, borde);
            if (et.esNombre) {
                dibujo.drawString(font, Estilo.recortar(font, et.texto, et.ancho - 10), et.x + 5, et.y + 4, Estilo.DORADO, false);
            } else {
                dibujarIcono(dibujo, et.dato.icono(), et.x + 4, et.y + 3);
                dibujo.drawString(font, Estilo.recortar(font, et.texto, et.ancho - ICONO - 12), et.x + ICONO + 8, et.y + 4, Estilo.TEXTO, false);
                if (hover && !et.dato.detalle().isEmpty()) {
                    bajoRaton = et.dato;
                }
            }
        }

        for (Simbolo sym : simbolos) {
            boolean hover = ratonX >= sym.x && ratonX < sym.x + SIMBOLO && ratonY >= sym.y && ratonY < sym.y + SIMBOLO;
            int ix = sym.x + (SIMBOLO - ICONO) / 2;
            int iy = sym.y + (SIMBOLO - ICONO) / 2;
            // Sombra suave sin fondo pesado; al pasar el ratón aparece un sutil marco dorado.
            if (hover) {
                Estilo.caja(dibujo, sym.x, sym.y, SIMBOLO, SIMBOLO, 0x88_1a130e, Estilo.DORADO);
                bajoRaton = sym.dato;
            }
            dibujarIcono(dibujo, sym.dato.icono(), ix + 1, iy + 1, 0xaa_000000);
            dibujarIcono(dibujo, sym.dato.icono(), ix, iy);
        }

        if (bajoRaton != null) {
            List<FormattedCharSequence> lineas = new ArrayList<>();
            lineas.addAll(font.split(Component.literal(bajoRaton.texto()).withColor(Estilo.DORADO), 180));
            for (String det : bajoRaton.detalle()) {
                lineas.addAll(font.split(Component.literal(det).withColor(Estilo.TEXTO), 180));
            }
            dibujo.renderTooltip(font, lineas, ratonX, ratonY);
        }
    }

    /** Dibuja los hechos ocurridos antes de la frase («Abrazaste a Marta», etc.), separados del diálogo. */
    void dibujarOcurrido(GuiGraphics dibujo, Font font, int izquierda, int arribaDialogo, int maxAncho, int ratonX, int ratonY) {
        if (vecino == null || vecino.ocurrido().isEmpty()) {
            return;
        }
        int y = arribaDialogo - 4;
        for (int i = vecino.ocurrido().size() - 1; i >= 0; i--) {
            Component evento = vecino.ocurrido().get(i);
            List<FormattedCharSequence> lineas = font.split(evento, Math.max(80, maxAncho - 18));
            int h = Math.max(14, lineas.size() * 10 + 4);
            int w = Math.min(maxAncho, lineas.stream().mapToInt(font::width).max().orElse(60) + 18);
            y -= h;
            Estilo.caja(dibujo, izquierda, y, w, h, 0xd8_142421, 0xff_8FD6C4);
            // Rombo pequeño para distinguirlo de lo hablado.
            dibujo.fill(izquierda + 5, y + 6, izquierda + 8, y + 7, 0xff_8FD6C4);
            dibujo.fill(izquierda + 6, y + 5, izquierda + 7, y + 8, 0xff_8FD6C4);
            int ly = y + 3;
            for (FormattedCharSequence linea : lineas) {
                dibujo.drawString(font, linea, izquierda + 12, ly, 0xff_8FD6C4, false);
                ly += 10;
            }
            if (ratonX >= izquierda && ratonX < izquierda + w && ratonY >= y && ratonY < y + h) {
                dibujo.renderTooltip(font, Component.literal("Esto pasó de verdad"), ratonX, ratonY);
            }
            y -= 2;
        }
    }

    static void dibujarAvisoDelTexto(GuiGraphics dibujo, Font font, List<FormattedCharSequence> renglones,
            int x, int y, int maxX, int altoRenglon, int ratonX, int ratonY) {
        for (FormattedCharSequence renglon : renglones) {
            if (ratonY >= y && ratonY < y + altoRenglon && ratonX >= x && ratonX < maxX) {
                var estilo = font.getSplitter().componentStyleAtWidth(renglon, ratonX - x);
                if (estilo != null && estilo.getHoverEvent() != null) {
                    dibujo.renderComponentHoverEffect(font, estilo, ratonX, ratonY);
                }
                return;
            }
            y += altoRenglon;
        }
    }

    static int contar(FormattedCharSequence renglon) {
        int[] letras = {0};
        renglon.accept((lugar, estilo, letra) -> ++letras[0] > 0);
        return letras[0];
    }

    static FormattedCharSequence primeras(FormattedCharSequence renglon, int cuantas) {
        return destino -> {
            int[] van = {0};
            return renglon.accept((lugar, estilo, letra) -> van[0]++ >= cuantas || destino.accept(lugar, estilo, letra));
        };
    }

    static void dibujarIcono(GuiGraphics dibujo, String icono, int x, int y) {
        dibujarIcono(dibujo, icono, x, y, colorDe(icono));
    }

    private static void dibujarIcono(GuiGraphics dibujo, String icono, int x, int y, int color) {
        String[] pixeles = patronDe(icono);
        dibujo.drawManaged(() -> rellenar(dibujo, pixeles, x, y, color));
    }

    /** Conviene llamarlo dentro de {@code drawManaged}: cada cuadrito suelto es un envío a la tarjeta de video. */
    static void rellenar(GuiGraphics dibujo, String[] pixeles, int x, int y, int color) {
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

    private static int colorDe(String icono) {
        return switch (icono) {
            case "trabajo" -> 0xff_d9a760;
            case "humor_contento" -> 0xff_9cc46a;
            case "humor_normal" -> 0xff_e0d2b8;
            case "humor_triste" -> 0xff_7aa8e0;
            case "humor_enojado" -> 0xff_e06a5c;
            case "humor_asustado" -> 0xff_e8d46b;
            case "humor_apenado" -> 0xff_e894b0;
            case "humor_sorprendido" -> 0xff_8fd6c4;
            case "personalidad" -> 0xff_e0b05c;
            case "edad" -> 0xff_c4b299;
            case "pareja" -> 0xff_f06e88;
            case "soltero" -> 0xff_a89885;
            case "familia" -> 0xff_8bc47a;
            case "fe" -> 0xff_f0d680;
            case "trato" -> 0xff_e8a87c;
            case "tono" -> 0xff_9cc8e8;
            case "porque" -> 0xff_e0b05c;
            default -> Estilo.TENUE;
        };
    }

    static String resumenEstaba(List<RedDeVecinos.Dato> estaba) {
        return estaba.stream().filter(RedDeVecinos.Dato::siempre).map(RedDeVecinos.Dato::texto)
                .filter(texto -> !texto.isEmpty()).collect(java.util.stream.Collectors.joining(" · "));
    }

    static String iconoDeHumor(List<RedDeVecinos.Dato> estaba) {
        return estaba.stream().map(RedDeVecinos.Dato::icono).filter(icono -> icono.startsWith("humor_")).findFirst().orElse("");
    }

    static List<FormattedCharSequence> tooltipDeDatos(Font font, List<RedDeVecinos.Dato> datos) {
        List<FormattedCharSequence> lineas = new ArrayList<>();
        for (int i = 0; i < datos.size(); i++) {
            RedDeVecinos.Dato dato = datos.get(i);
            if (i > 0) {
                lineas.add(FormattedCharSequence.EMPTY);
            }
            lineas.addAll(font.split(Component.literal(dato.texto()).withColor(dato.siempre() ? Estilo.DORADO : 0xff_9cc8e8), 230));
            for (String det : dato.detalle()) {
                lineas.addAll(font.split(Component.literal("· " + det).withColor(Estilo.TEXTO), 230));
            }
        }
        return lineas;
    }

    private static String[] patronDe(String icono) {
        return switch (icono) {
            case "trabajo" -> new String[] {"..XXXXX..", "..X...X..", "XXXXXXXXX", "X.......X", "X..XXX..X", "X.......X", "XXXXXXXXX", ".........", "........."};
            case "humor_contento" -> new String[] {"..XXXXX..", ".X.....X.", "X.X...X.X", "X.......X", "X.X...X.X", "X..XXX..X", ".X.....X.", "..XXXXX..", "........."};
            case "humor_normal" -> new String[] {"..XXXXX..", ".X.....X.", "X.X...X.X", "X.......X", "X.......X", "X.XXXXX.X", ".X.....X.", "..XXXXX..", "........."};
            case "humor_triste" -> new String[] {"..XXXXX..", ".X.....X.", "X.X...X.X", "X.......X", "X..XXX..X", "X.X...X.X", ".X.....X.", "..XXXXX..", "........."};
            case "humor_enojado" -> new String[] {"..XXXXX..", ".X.....X.", "X.XX.XX.X", "X..X.X..X", "X.......X", "X.XXXXX.X", ".X.....X.", "..XXXXX..", "........."};
            case "humor_asustado" -> new String[] {"..XXXXX..", ".X.....X.", "X.X...X.X", "X.......X", "X..XXX..X", "X..X.X..X", ".X..X..X.", "..XXXXX..", "........."};
            case "humor_apenado" -> new String[] {"..XXXXX..", ".X.....X.", "X.X...X.X", "XX.....XX", "X..XXX..X", "X.......X", ".X.....X.", "..XXXXX..", "........."};
            case "humor_sorprendido" -> new String[] {"..XXXXX..", ".X.....X.", "X.X...X.X", "X.......X", "X...X...X", "X..X.X..X", ".X..X..X.", "..XXXXX..", "........."};
            case "personalidad" -> new String[] {"....X....", "...XXX...", "XXXXXXXXX", ".XXXXXXX.", "..XXXXX..", ".XXX.XXX.", ".X.....X.", ".........", "........."};
            case "edad" -> new String[] {".XXXXXXX.", "..X...X..", "...X.X...", "....X....", "...X.X...", "..XXXXX..", ".XXXXXXX.", ".........", "........."};
            case "pareja" -> new String[] {".XX...XX.", "XXXX.XXXX", "XXXXXXXXX", ".XXXXXXX.", "..XXXXX..", "...XXX...", "....X....", ".........", "........."};
            case "soltero" -> new String[] {".XX...XX.", "X..X.X..X", "X...X...X", ".X.....X.", "..X...X..", "...X.X...", "....X....", ".........", "........."};
            case "familia" -> new String[] {"....X....", "...XXX...", "..XXXXX..", ".XXXXXXX.", ".X..X..X.", ".X.XXX.X.", ".XXXXXXX.", ".........", "........."};
            case "fe" -> new String[] {"....X....", "....X....", ".XXXXXXX.", "....X....", "....X....", "....X....", "...XXX...", ".........", "........."};
            case "trato" -> new String[] {"..X...X..", ".X.X.X.X.", "X..XXX..X", "X.XXXXX.X", ".X..X..X.", "..X...X..", ".........", ".........", "........."};
            case "tono" -> new String[] {".XXXXXXX.", "X.......X", "X.X.X.X.X", "X..X.X..X", ".XXXXXXX.", "..XX.....", ".X.......", ".........", "........."};
            case "porque" -> new String[] {"..XXXXX..", ".X.....X.", "X.....X.X", "....XX...", "...X.....", ".........", "...X.....", ".........", "........."};
            default -> new String[] {"..XXXXX..", ".X.....X.", "X...X...X", "X.......X", "X...X...X", "X...X...X", ".X.....X.", "..XXXXX..", "........."};
        };
    }
}
