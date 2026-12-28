package rebalia.mod.mente;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Lo que alguien ya le dijo a un jugador, para no repetirse. Cada frase es un número, que ocupa mucho menos que su texto. */
public final class LoDicho {
    /** Las últimas que recuerda. */
    static final int CABEN = 20;
    private static final long NUNCA = -1;

    /** De la más vieja a la más nueva. */
    final List<Integer> frases = new ArrayList<>();
    /** Cuándo hablaron por última vez, en el reloj del jugador. */
    long cuando = NUNCA;
    /** Lo que pasó antes de esto ya lo hablaron. */
    long hablado = NUNCA;

    /** Lo que le ha hecho hoy desde el menú, y cuántas veces. No se guarda: al abrir el servidor empieza de cero. */
    private final Map<String, Integer> veces = new HashMap<>();
    private final Set<String> seNego = new HashSet<>();
    private long dia;
    /** Cómo le cayó lo último, para quien administra. */
    private Intento ultimo;

    int veces(String accion, long hoy) {
        if (hoy != dia) {
            dia = hoy;
            veces.clear();
            seNego.clear();
        }
        return veces.getOrDefault(accion, 0);
    }

    /** Si hoy ya le dijo que no. */
    boolean seNego(String accion) {
        return seNego.contains(accion);
    }

    void anotar(String accion, long hoy, Intento como) {
        veces.put(accion, veces(accion, hoy) + 1);
        ultimo = como;
        if (como.fin().cuanto < 0) {
            seNego.add(accion);
        }
    }

    public Intento ultimo() {
        return ultimo;
    }

    /** Desde la última vez que hablaron, en ticks; -1 si nunca. */
    public long hace(long ahora) {
        return cuando == NUNCA ? -1 : ahora - cuando;
    }

    public void hablaron(long ahora) {
        cuando = ahora;
    }

    /** Hace cuántas frases la dijo; 0 es la última. -1 si no se acuerda. */
    public int hace(String texto) {
        int donde = frases.lastIndexOf(texto.hashCode());
        return donde < 0 ? -1 : frases.size() - 1 - donde;
    }

    public void anotar(String texto) {
        Integer cual = texto.hashCode();
        frases.remove(cual);
        frases.add(cual);
        if (frases.size() > CABEN) {
            frases.removeFirst();
        }
    }
}
