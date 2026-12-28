package rebalia.mod.mente;

import java.util.HashMap;
import java.util.Map;
import java.util.function.UnaryOperator;

/** Atajos para mapas. */
final class Mapas {
    private Mapas() {
    }

    static <K, V> Map<K, V> cambiar(Map<K, V> mapa, UnaryOperator<V> como) {
        Map<K, V> nuevo = new HashMap<>();
        mapa.forEach((clave, valor) -> nuevo.put(clave, como.apply(valor)));
        return nuevo;
    }
}
