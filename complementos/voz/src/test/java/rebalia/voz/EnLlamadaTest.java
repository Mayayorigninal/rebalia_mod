package rebalia.voz;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EnLlamadaTest {
    private static final UUID ANA = new UUID(1, 1);
    private static final UUID BETO = new UUID(1, 2);
    private static final UUID CARO = new UUID(1, 3);
    private static final UUID DANI = new UUID(1, 4);

    private static EnLlamada en(int habla, int oye, String mundo, double x) {
        return new EnLlamada(habla, oye, mundo, x, 64, 0);
    }

    @Test
    void soloOyenLosDeSuLlamada() {
        var todos = Map.of(ANA, en(1, 1, "a", 0), BETO, en(0, 1, "a", 500), CARO, en(1, 1, "nether", 0), DANI, en(2, 2, "a", 500));
        assertEquals(Set.of(BETO, CARO), Set.copyOf(EnLlamada.quienesOyen(todos, ANA, 24)));
        assertEquals(List.of(), EnLlamada.quienesOyen(todos, BETO, 24), "tiene apagado su micrófono");
        assertEquals(List.of(), EnLlamada.quienesOyen(todos, DANI, 24), "no hay nadie más en la suya");
        assertEquals(List.of(), EnLlamada.quienesOyen(todos, new UUID(1, 9), 24), "no está en ninguna");
    }

    @Test
    void aQuienEstaJuntoNoLeLlegaDosVeces() {
        var todos = Map.of(ANA, en(1, 1, "a", 0), BETO, en(1, 1, "a", 5));
        assertEquals(List.of(), EnLlamada.quienesOyen(todos, ANA, 24));
        assertEquals(List.of(BETO), EnLlamada.quienesOyen(todos, ANA, 0));
    }
}
