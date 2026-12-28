package rebalia.mod.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** En las calles anchas la gente se reparte de orilla a orilla, sin salirse ni dar saltos. */
class RutaTest {
    private static Ruta esquina(double... anchos) {
        return new Ruta(List.of(new Punto("a", 0, 64, 0), new Punto("b", 30, 64, 0), new Punto("c", 30, 64, 30)),
                List.of(anchos[0], anchos[1]));
    }

    @Test
    void sinAnchoTodosVanCercaDelCentro() {
        Ruta ruta = esquina(0, 0);
        assertEquals(0.2, ruta.carril(15, 0), 1e-9);
        assertEquals(0.55, ruta.carril(15, 1), 1e-9);
    }

    @Test
    void enUnaCalleAnchaLlenanSuMitad() {
        Ruta ruta = esquina(7, 0);
        assertEquals(0.2, ruta.carril(15, 0), 1e-9);
        assertEquals(2.9, ruta.carril(15, 1), 1e-9);
        assertEquals(0.55, ruta.carril(45, 1), 1e-9);
        assertEquals(0.55, ruta.carril(30, 1), 1e-6);
    }

    @Test
    void nadieSaltaNiVaParaAtrasNiSeSaleDeLaCalle() {
        for (double[] anchos : new double[][] {{0, 0}, {7, 7}, {7, 3}, {3, 9}, {9, 0}}) {
            for (double lado : new double[] {0, 0.5, 1}) {
                Ruta ruta = esquina(anchos);
                Posicion antes = ruta.en(0, ruta.carril(0, lado), new Posicion());
                for (double avance = 0.13; avance < ruta.largo(); avance += 0.13) {
                    Posicion ahora = ruta.en(avance, ruta.carril(avance, lado), new Posicion());
                    double paso = Math.hypot(ahora.x - antes.x, ahora.z - antes.z);
                    assertTrue(paso < 0.27 && paso > 0.03, anchos[0] + " y " + anchos[1] + ", avance " + avance + ": paso de " + paso);
                    assertTrue(ahora.x <= 30 + Math.max(anchos[1], 2) / 2 && ahora.z >= -Math.max(anchos[0], 2) / 2);
                    antes = ahora;
                }
            }
        }
    }
}
