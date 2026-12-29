package rebalia.mod.dialogo;

import java.util.ArrayList;
import java.util.List;
import rebalia.mod.mente.Perfil;

/**
 * En qué momento se dijo una frase, para poder juzgarla después sin haber estado ahí.
 *
 * @param antes  lo que se habían dicho justo antes, de lo más viejo a lo más nuevo
 * @param estaba cómo se sentía quien la dijo, con qué tono y cómo se llevaban
 * @param porque por qué dijo esa y no otra
 */
public record Situacion(List<String> antes, List<String> estaba, List<String> porque) {
    public static final Situacion NADA = new Situacion(List.of(), List.of(), List.of());
    private static final int CUANTAS_ANTES = 6;

    /** La de la línea número «cual» de esa plática. */
    public static Situacion de(List<Historial.Linea> lineas, int cual) {
        if (cual < 0 || cual >= lineas.size()) {
            return NADA;
        }
        return de(lineas.subList(Math.max(0, cual - CUANTAS_ANTES), cual).stream().map(Situacion::renglon).toList(), lineas.get(cual).estaba());
    }

    public static Situacion de(List<String> antes, List<Perfil.Dato> estaba) {
        List<String> como = new ArrayList<>();
        List<String> porque = new ArrayList<>();
        for (Perfil.Dato uno : estaba) {
            if (uno.icono().equals(AlDecirlo.PORQUE)) {
                porque.addAll(uno.detalle());
            } else {
                como.add(uno.detalle().isEmpty() ? uno.texto() : uno.texto() + ": " + String.join(". ", uno.detalle()));
            }
        }
        return new Situacion(antes, List.copyOf(como), List.copyOf(porque));
    }

    private static String renglon(Historial.Linea una) {
        String texto = String.join(" ", una.partes().stream().map(Parte::texto).toList());
        return una.tiene(Parte.Clase.EVENTO) ? "(" + texto + ")" : (una.quien().isEmpty() ? "Jugador" : una.quien()) + ": " + texto;
    }
}
