package rebalia.mod.dialogo;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import rebalia.mod.datos.Hora;

/** Cuánto debe pasar desde que algo se anotó: «1 dia», «12 horas» o «20 horas reales». */
public record Espera(double cantidad, Unidad unidad) {
    public enum Unidad { DIAS, HORAS, REAL }

    private static final Pattern FORMA = Pattern.compile("(\\d+(?:\\.\\d+)?) *(d[ií]a|hora|minuto)s?( +real(?:es)?)?");
    private static final double MILISEGUNDOS_POR_MINUTO = 60_000;

    /** Null si no se entiende. */
    static Espera de(String texto) {
        Matcher partes = FORMA.matcher(texto);
        if (!partes.matches()) {
            return null;
        }
        double cantidad = Double.parseDouble(partes.group(1));
        boolean real = partes.group(3) != null;
        return switch (partes.group(2)) {
            case "hora" -> real ? new Espera(cantidad * 60, Unidad.REAL) : new Espera(cantidad, Unidad.HORAS);
            // «10 minutos» a secas casi siempre quiere decir minutos de verdad, y del juego serían 8 segundos.
            case "minuto" -> real ? new Espera(cantidad, Unidad.REAL) : null;
            default -> real ? new Espera(cantidad * 24 * 60, Unidad.REAL) : new Espera(cantidad, Unidad.DIAS);
        };
    }

    /** Un día del juego es otro al amanecer, no 24 horas después: «vuelve mañana» se cumple mañana. */
    public boolean yaPaso(Instante desde, Instante ahora) {
        if (unidad == Unidad.REAL) {
            return ahora.real() - desde.real() >= cantidad * MILISEGUNDOS_POR_MINUTO;
        }
        // Si alguien atrasó el reloj del mundo, se cuentan los ticks que de verdad corrieron.
        boolean atrasado = ahora.hora() < desde.hora();
        if (unidad == Unidad.HORAS) {
            long pasaron = atrasado ? ahora.ticks() - desde.ticks() : ahora.hora() - desde.hora();
            return pasaron >= cantidad * Hora.DIA / 24;
        }
        return atrasado ? ahora.ticks() - desde.ticks() >= cantidad * Hora.DIA
                : Math.floorDiv(ahora.hora(), Hora.DIA) - Math.floorDiv(desde.hora(), Hora.DIA) >= cantidad;
    }
}
