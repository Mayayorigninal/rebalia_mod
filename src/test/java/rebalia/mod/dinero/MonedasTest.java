package rebalia.mod.dinero;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class MonedasTest {
    private final Monedas monedas = Monedas.DE_FABRICA;

    @Test
    void repartirDaLasMenosMonedas() {
        assertArrayEquals(new int[] {4, 3, 2, 1}, monedas.repartir(1234));
        assertArrayEquals(new int[] {0, 0, 0, 0}, monedas.repartir(0));
    }

    @Test
    void siNoLasTraeJustasSeLeDaVuelto() {
        Monedas.Cobro cobro = monedas.cobrar(new int[] {0, 0, 0, 1}, 150);
        assertArrayEquals(new int[] {0, 0, 0, 1}, cobro.quita());
        assertEquals(850, cobro.vuelto());
        // Con dos de cien y una de mil, no se rompe la de mil.
        cobro = monedas.cobrar(new int[] {3, 0, 2, 1}, 150);
        assertArrayEquals(new int[] {0, 0, 2, 0}, cobro.quita());
        assertEquals(50, cobro.vuelto());
        assertNull(monedas.cobrar(new int[] {9, 0, 1, 0}, 110));
        assertNull(monedas.cobrar(new int[] {9, 0, 1, 0}, -1));
    }

    /** Con cualquier mezcla de monedas, cualquier valor y cualquier precio: nunca se cobra de más ni de menos. */
    @Test
    void cobrarSiempreCuadra() {
        var azar = new Random(7);
        for (int vez = 0; vez < 200_000; vez++) {
            int dos = 2 + azar.nextInt(12);
            int tres = dos * (2 + azar.nextInt(9));
            var unas = new Monedas(List.of(1, dos, tres, tres * (2 + azar.nextInt(9))));
            int[] lleva = {azar.nextInt(20), azar.nextInt(20), azar.nextInt(10), azar.nextInt(5)};
            long tiene = unas.suma(lleva);
            long precio = azar.nextLong(tiene + 20);
            Monedas.Cobro cobro = unas.cobrar(lleva, precio);
            assertEquals(precio <= tiene, cobro != null);
            if (cobro != null) {
                assertEquals(precio, unas.suma(cobro.quita()) - cobro.vuelto());
                assertTrue(cobro.vuelto() >= 0);
                for (int i = 0; i < Monedas.TIERS; i++) {
                    assertTrue(cobro.quita()[i] >= 0 && cobro.quita()[i] <= lleva[i]);
                }
                assertEquals(cobro.vuelto(), unas.suma(unas.repartir(cobro.vuelto())));
            }
        }
    }

    @Test
    void losValoresDebenServirParaDarCambio() {
        assertNull(Monedas.queTienenDeMalo(List.of(1, 10, 100, 1000)));
        assertNotNull(Monedas.queTienenDeMalo(List.of(2, 10, 100, 1000)));
        assertNotNull(Monedas.queTienenDeMalo(List.of(1, 10, 25, 1000)));
        assertNotNull(Monedas.queTienenDeMalo(List.of(1, 10, 10, 1000)));
        assertNotNull(Monedas.queTienenDeMalo(List.of(1, 0, 10, 1000)));
        assertNotNull(Monedas.queTienenDeMalo(List.of(1, 10, 100)));
    }
}
