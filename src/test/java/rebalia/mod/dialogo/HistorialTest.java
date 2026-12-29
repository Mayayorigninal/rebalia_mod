package rebalia.mod.dialogo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** Lo que un jugador y cada personaje se han dicho. */
class HistorialTest {
    private static List<Historial.Linea> lineas(int desde, int cuantas) {
        return IntStream.range(desde, desde + cuantas).mapToObj(i -> new Historial.Linea("Rosa", i, List.of(Parte.dicho("frase " + i)), List.of(), List.of())).toList();
    }

    @Test
    void guardaLoUltimoDeCadaQuien() {
        var historial = new Historial();
        historial.anotar("rosa", "Rosa", lineas(0, 8), 10);
        historial.anotar("lucio", "Lucio", lineas(0, 1), 10);
        historial.anotar("rosa", "Rosa Olmo", lineas(8, 4), 10);
        assertEquals("frase 2", historial.con("rosa").lineas().getFirst().partes().getFirst().texto());
        assertEquals(10, historial.con("rosa").lineas().size());
        assertEquals(List.of("Rosa Olmo", "Lucio"), historial.todos().stream().map(Historial.Personaje::nombre).toList());
        historial.anotar("pedro", "Pedro", lineas(0, 1), 0);
        assertNull(historial.con("pedro"));
    }

    @Test
    void variosGolpesSeguidosSonUnaLinea() {
        var historial = new Historial();
        var golpe = Parte.evento("Le pegaste a Rosa", "");
        for (long hora : new long[] {0, 10, 600, 5000}) {
            historial.ocurrio("rosa", "Rosa", hora, golpe, 10);
        }
        assertEquals(List.of(0L, 5000L), historial.con("rosa").lineas().stream().map(Historial.Linea::hora).toList());
        assertTrue(historial.con("rosa").lineas().getFirst().tiene(Parte.Clase.EVENTO));
    }

    @Test
    void noCreceSinFin() {
        var historial = new Historial();
        for (int i = 0; i < 60; i++) {
            historial.anotar("vecino_" + i, "Vecino", lineas(0, 80), 80);
        }
        assertTrue(historial.todos().stream().mapToInt(uno -> uno.lineas().size()).sum() <= Historial.EN_TOTAL);
        assertEquals("vecino_59", historial.todos().getFirst().clave());
        assertNull(historial.con("vecino_0"));
    }
}
