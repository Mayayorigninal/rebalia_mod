package rebalia.mod.caminos;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;
import rebalia.mod.caminos.Trazo.Huella;

/** De muchas pisadas quedan los puntos justos. */
class TrazoTest {
    private final Trazo trazo = new Trazo();

    private void caminar(double x1, double z1, double x2, double z2) {
        double largo = Math.hypot(x2 - x1, z2 - z1);
        for (double paso = 0; paso <= largo; paso += 0.2) {
            // Nadie camina perfectamente derecho.
            double titubeo = Math.sin(paso) * 0.2;
            trazo.pisar(new Huella(null, x1 + (x2 - x1) * paso / largo + titubeo, 64,
                    z1 + (z2 - z1) * paso / largo + titubeo, false));
        }
    }

    private static Huella punto(String nombre, double x, double z) {
        return new Huella(nombre, x, 64, z, false);
    }

    @Test
    void unaRectaSonDosPuntos() {
        trazo.pisar(punto("casa", 0, 0));
        caminar(0, 0, 30, 0);
        trazo.pisar(punto("plaza", 30, 0));
        assertEquals(List.of(punto("casa", 0, 0), punto("plaza", 30, 0)), Trazo.esquinas(trazo.huellas(), (a, b) -> true));
    }

    @Test
    void unaVueltaAgregaSuEsquina() {
        trazo.pisar(punto("casa", 0, 0));
        caminar(0, 0, 20, 0);
        caminar(20, 0, 20, 20);
        trazo.pisar(punto("plaza", 20, 20));
        List<Huella> esquinas = Trazo.esquinas(trazo.huellas(), (a, b) -> true);
        assertEquals(3, esquinas.size());
        assertEquals(20, esquinas.get(1).x(), 0.5);
        assertEquals(0, esquinas.get(1).z(), 0.5);
    }

    @Test
    void lasPuertasYLosPuntosQueYaExistianSeQuedan() {
        trazo.pisar(punto("casa", 0, 0));
        caminar(0, 0, 10, 0);
        trazo.pisar(new Huella(null, 10.5, 64, 0.5, true));
        trazo.pisar(new Huella(null, 10.5, 64, 0.5, true));
        caminar(11, 0, 20, 0);
        trazo.pisar(punto("cruce", 20, 0));
        caminar(20, 0, 30, 0);
        trazo.pisar(punto("plaza", 30, 0));
        List<Huella> esquinas = Trazo.esquinas(trazo.huellas(), (a, b) -> true);
        assertEquals(4, esquinas.size());
        assertEquals(true, esquinas.get(1).puerta());
        assertEquals("cruce", esquinas.get(2).punto());
    }

    @Test
    void siLaRectaEstorbaSeParteAunqueSeaCorta() {
        trazo.pisar(punto("casa", 0, 0));
        caminar(0, 0, 10, 0);
        trazo.pisar(punto("plaza", 10, 0));
        // Un poste a la mitad: ningún tramo puede pasar de x < 4.9 a x > 5.1 de una vez.
        List<Huella> esquinas = Trazo.esquinas(trazo.huellas(), (a, b) -> a.x() > 4.4 || b.x() < 5.6);
        assertEquals("casa", esquinas.getFirst().punto());
        assertEquals("plaza", esquinas.getLast().punto());
        for (int i = 1; i < esquinas.size(); i++) {
            Huella a = esquinas.get(i - 1);
            Huella b = esquinas.get(i);
            assertEquals(true, a.x() > 4.4 || b.x() < 5.6);
        }
    }
}
