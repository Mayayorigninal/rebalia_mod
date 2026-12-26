package rebalia.mod.dialogo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/** Lo que alguien dijo hace poco, para no repetirlo, y cómo elige lo que sigue. */
public final class Dichas {
    /** Cuánto tarda en poder repetir algo, en ticks. */
    private final int olvido;
    private final Map<String, Long> cuando = new HashMap<>();

    public Dichas(int olvido) {
        this.olvido = olvido;
    }

    public void anotar(String clave, long ahora) {
        cuando.values().removeIf(antes -> ahora - antes > olvido);
        cuando.put(clave, ahora);
    }

    public boolean recuerda(String clave, long ahora) {
        Long antes = cuando.get(clave);
        return antes != null && ahora - antes <= olvido;
    }

    /**
     * De lo que se cumple, gana lo que más condiciones pide: bajo la lluvia, «¡Me empapo!» antes que «Buen día».
     * Si varias empatan, una al azar. Null si nada viene al caso.
     */
    public static <T extends Repertorio.Ocasion> T elegir(List<T> todas, Contexto contexto, Predicate<T> sirve) {
        List<T> mejores = new ArrayList<>();
        int mayor = 0;
        for (T una : todas) {
            int peso = una.si().peso();
            // Primero lo barato: casi todas se descartan sin revisar sus condiciones.
            if (peso < mayor || !sirve.test(una) || !una.si().seCumple(contexto)) {
                continue;
            }
            if (peso > mayor) {
                mejores.clear();
                mayor = peso;
            }
            mejores.add(una);
        }
        return mejores.isEmpty() ? null : mejores.get(contexto.azar(mejores.size()));
    }
}
