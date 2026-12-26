package rebalia.mod.dinero;

import java.util.Map;
import java.util.TreeMap;

/**
 * Cuánto se ha vendido o comprado de cada cosa que tiene límite. Lo que se va surtiendo se calcula al preguntar, sin
 * que nadie tenga que pasar cada día a reponerlo.
 */
public final class Existencias {
    /** @param dia el del juego en que se contó por última vez */
    public record Gasto(int usados, long dia) {
    }

    private final Map<String, Gasto> gastos;
    private final Runnable alCambiar;

    public Existencias(Map<String, Gasto> gastos, Runnable alCambiar) {
        this.gastos = new TreeMap<>(gastos);
        this.alCambiar = alCambiar;
    }

    public Map<String, Gasto> gastos() {
        return Map.copyOf(gastos);
    }

    /** {@link Renglon#SIN_LIMITE} si nunca se acaba. */
    public int quedan(String tienda, Renglon renglon, long hoy) {
        return renglon.hay() == Renglon.SIN_LIMITE ? Renglon.SIN_LIMITE
                : Math.max(0, renglon.hay() - usados(tienda, renglon, hoy));
    }

    private int usados(String tienda, Renglon renglon, long hoy) {
        Gasto gasto = gastos.get(clave(tienda, renglon));
        if (gasto == null) {
            return 0;
        }
        // Si alguien regresa el reloj, no se surte de más.
        long dias = Math.max(0, hoy - gasto.dia());
        return (int) Math.max(0, gasto.usados() - Math.min(dias, Integer.MAX_VALUE) * renglon.surte());
    }

    public void gastar(String tienda, Renglon renglon, int veces, long hoy) {
        if (renglon.hay() != Renglon.SIN_LIMITE) {
            gastos.put(clave(tienda, renglon), new Gasto(usados(tienda, renglon, hoy) + veces, hoy));
            alCambiar.run();
        }
    }

    /** Llena otra vez una tienda. */
    public void surtir(String tienda) {
        if (gastos.keySet().removeIf(clave -> clave.startsWith(tienda + "/"))) {
            alCambiar.run();
        }
    }

    /** No depende del lugar en la lista, así que se pueden acomodar y agregar cosas sin que se surta lo demás. */
    private static String clave(String tienda, Renglon renglon) {
        return tienda + "/" + renglon.clave();
    }
}
