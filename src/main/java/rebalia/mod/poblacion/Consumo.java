package rebalia.mod.poblacion;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/**
 * Cuenta cuánto tiempo del servidor gasta el mod, repartido por tarea. Es lo que enseña «/rebalia consumo».
 * No incluye lo que Minecraft gasta por su cuenta en cada criatura, como mandar su posición a los jugadores.
 */
public final class Consumo {
    /** Un minuto. */
    public static final int VENTANA = 1200;

    /** Cada tarea que se mide por separado. */
    public enum Parte {
        CAMINAR("Mover los cuerpos"),
        REPARTIR("Decidir quién aparece"),
        APARECER("Aparecer y desaparecer"),
        RUTAS("Rodear obstáculos"),
        HABLAR("Saludos, frases y charlas"),
        PELEAR("Vigilar y pelear"),
        MENTE("Sentir, decidir y platicar");

        public final String nombre;

        Parte(String nombre) {
            this.nombre = nombre;
        }
    }

    /** Lo que gastó un NPC, en milisegundos por tick. */
    public record Gasto(String id, double milisegundos) {
    }

    private final long[] actual = new long[Parte.values().length];
    private final long[][] historia = new long[Parte.values().length][VENTANA];
    private final long[] totales = new long[VENTANA];
    private int ticks;
    private List<Gasto> mayores = List.of();

    public void sumar(Parte parte, long nanos) {
        actual[parte.ordinal()] += nanos;
    }

    void cerrarTick() {
        int casilla = ticks % VENTANA;
        long total = 0;
        for (int i = 0; i < actual.length; i++) {
            historia[i][casilla] = actual[i];
            total += actual[i];
            actual[i] = 0;
        }
        totales[casilla] = total;
        ticks++;
    }

    /** Cada minuto se guarda quiénes gastaron más y se empieza a contar de nuevo. */
    void cerrarMinuto(Collection<Vecino> vecinos) {
        mayores = vecinos.stream().map(v -> new Gasto(v.ficha().id(), v.tomarGasto() / 1e6 / VENTANA))
                .sorted((a, b) -> Double.compare(b.milisegundos(), a.milisegundos())).toList();
    }

    public List<Gasto> mayores() {
        return mayores;
    }

    private int medidos() {
        return Math.min(ticks, VENTANA);
    }

    /** Milisegundos por tick, en promedio. */
    public double promedio(Parte parte) {
        return promedio(historia[parte.ordinal()]);
    }

    public double promedio() {
        return promedio(totales);
    }

    private double promedio(long[] valores) {
        return medidos() == 0 ? 0 : Arrays.stream(valores, 0, medidos()).sum() / 1e6 / medidos();
    }

    /** El valor que solo supera ese porcentaje de los ticks más pesados; 0 da el peor de todos. */
    public double entreLosPeores(double porcentaje) {
        if (medidos() == 0) {
            return 0;
        }
        long[] orden = Arrays.copyOf(totales, medidos());
        Arrays.sort(orden);
        return orden[(int) Math.floor((orden.length - 1) * (1 - porcentaje / 100))] / 1e6;
    }

    public void reiniciar() {
        ticks = 0;
        mayores = List.of();
    }
}
