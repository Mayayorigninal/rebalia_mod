package rebalia.mod.mente;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;
import rebalia.mod.datos.Reglas;

class PeligrosTest {
    private static final Peligros PELIGROS = Reglas.delMod().peligros();
    private static final Set<Reaccion> TODO = EnumSet.allOf(Reaccion.class);

    private static Caracter con(Map<Rasgo, Integer> escrito) {
        return Caracter.de(Collections.nCopies(Rasgo.values().length, 50), Map.of()).con(escrito, Map.of());
    }

    private static double cuanto(Situacion cual, boolean guerrero, Caracter suyo, Reaccion una) {
        var azar = new Random(7);
        int veces = 0;
        for (int i = 0; i < 4000; i++) {
            veces += PELIGROS.decidir(cual, guerrero, suyo, TODO, azar.nextDouble()) == una ? 1 : 0;
        }
        return veces / 4000.0;
    }

    @Test
    void cadaSituacionTieneAlMenosDosSalidas() {
        for (Situacion cual : Situacion.values()) {
            for (boolean guerrero : List.of(true, false)) {
                assertTrue(PELIGROS.opciones().get(cual).get(guerrero).size() >= 2, cual + " " + guerrero);
            }
        }
    }

    @Test
    void quienNoSabePelearCasiSiempreHuye() {
        var comun = con(Map.of());
        assertEquals(0.10, cuanto(Situacion.LE_PEGAN, false, comun, Reaccion.PELEAR), 0.03);
        assertEquals(0.75, cuanto(Situacion.LE_PEGAN, true, comun, Reaccion.PELEAR), 0.03);
        assertTrue(cuanto(Situacion.LE_PEGAN, false, comun, Reaccion.HUIR) > 0.5);
    }

    @Test
    void elCaracterMueveLaDecision() {
        var bravo = con(Map.of(Rasgo.VALOR, 95, Rasgo.GENIO, 95, Rasgo.NERVIOS, 10));
        var miedoso = con(Map.of(Rasgo.VALOR, 5, Rasgo.GENIO, 20, Rasgo.NERVIOS, 95));
        assertTrue(cuanto(Situacion.LE_PEGAN, false, bravo, Reaccion.PELEAR) > 0.3);
        assertTrue(cuanto(Situacion.LE_PEGAN, false, miedoso, Reaccion.PELEAR) < 0.04);
        assertTrue(cuanto(Situacion.LE_PEGAN, false, miedoso, Reaccion.HUIR) > cuanto(Situacion.LE_PEGAN, false, bravo, Reaccion.HUIR));
    }

    @Test
    void soloEscogeLoQueSePuede() {
        for (double azar = 0; azar < 1; azar += 0.01) {
            assertEquals(Reaccion.HUIR, PELIGROS.decidir(Situacion.LE_PEGAN, false, con(Map.of()), Set.of(Reaccion.HUIR), azar));
        }
        assertNull(PELIGROS.decidir(Situacion.LE_PEGAN, false, con(Map.of()), Set.of(), 0.5));
    }
}
