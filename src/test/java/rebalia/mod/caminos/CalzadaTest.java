package rebalia.mod.caminos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import rebalia.mod.caminos.Calzada.Franja;
import rebalia.mod.caminos.Calzada.Tramo;
import rebalia.mod.caminos.Trazo.Huella;
import rebalia.mod.datos.Calle;
import rebalia.mod.datos.Caminos;
import rebalia.mod.datos.Punto;

/** Una calle se mide caminándola una vez, y caminarla otra vez no hace otra. */
class CalzadaTest {
    private final SueloFalso suelo = new SueloFalso();

    private List<Tramo> trazar(List<Huella> huellas) {
        List<Huella> esquinas = Trazo.esquinas(huellas, suelo::seCamina);
        var calzada = new Calzada(suelo, huellas);
        List<Franja> franjas = new ArrayList<>();
        for (int i = 1; i < esquinas.size(); i++) {
            franjas.add(calzada.medir(esquinas.get(i - 1), esquinas.get(i)));
        }
        return Calzada.juntar(calzada.centrar(esquinas, franjas, huella -> huella.punto() != null || huella.puerta()));
    }

    @Test
    void unaPasadaBastaParaSaberElAncho() {
        suelo.pintar("grava", 0, 0, 60, 4);
        List<Tramo> calle = trazar(SueloFalso.andar(null, null, 1, 2.5, 59, 2.5));
        assertEquals(1, calle.size());
        assertEquals(5, calle.getFirst().ancho());
    }

    @Test
    void aunqueSeCaminePorLaOrillaElCentroQuedaEnMedio() {
        suelo.pintar("grava", 0, 0, 60, 6);
        for (double orilla : new double[] {0.6, 6.4}) {
            List<Tramo> calle = trazar(SueloFalso.andar(null, null, 1, orilla, 59, orilla));
            assertEquals(1, calle.size());
            assertEquals(7, calle.getFirst().ancho(), 1);
            for (Huella punto : calle.getFirst().puntos()) {
                assertEquals(3.5, punto.z(), 0.4);
            }
        }
    }

    @Test
    void losLugaresConNombreNoSeMueven() {
        suelo.pintar("grava", 0, 0, 60, 6);
        List<Huella> puntos = trazar(SueloFalso.andar("tienda", "banca", 1, 0.6, 59, 0.6)).getFirst().puntos();
        assertEquals(4, puntos.size());
        assertEquals(0.6, puntos.getFirst().z());
        assertEquals(3.5, puntos.get(1).z(), 0.4);
        assertEquals(3.5, puntos.get(2).z(), 0.4);
        assertEquals("banca", puntos.getLast().punto());
    }

    @Test
    void unaVueltaSiguePorElCentro() {
        suelo.pintar("grava", 0, 0, 40, 4).pintar("grava", 36, 0, 40, 40);
        // Por la orilla de adentro y por la de afuera.
        for (double[] ida : new double[][] {{1, 4.2, 36.6, 4.2, 36.6, 39}, {1, 0.8, 40.2, 0.8, 40.2, 39}}) {
            List<Tramo> calle = trazar(SueloFalso.andar(null, null, ida));
            assertEquals(1, calle.size(), calle.toString());
            assertEquals(5, calle.getFirst().ancho(), 1);
            Huella esquina = calle.getFirst().puntos().get(1);
            assertEquals(38.5, esquina.x(), 0.8);
            assertEquals(2.5, esquina.z(), 0.8);
        }
    }

    @Test
    void unCallejonNoCambiaElAnchoDeLaCalle() {
        suelo.pintar("grava", 0, 0, 40, 6).pintar("grava", 41, 2, 80, 4);
        List<Tramo> calle = trazar(SueloFalso.andar(null, null, 1, 5.5, 38, 5.5, 42, 3.5, 79, 3.5));
        assertEquals(7, calle.getFirst().ancho(), 1);
        assertEquals(3, calle.getLast().ancho(), 0.6);
    }

    @Test
    void niUnCampoNiUnCuartoSonUnaCalle() {
        assertEquals(0, trazar(SueloFalso.andar(null, null, 1, 2.5, 59, 2.5)).getFirst().ancho());
        suelo.pintar("piso", 0, 0, 60, 6);
        assertEquals(0, trazar(SueloFalso.andar(null, null, 1, 2.5, 59, 2.5)).getFirst().ancho());
    }

    @Test
    void siHayUnaFuenteEnMedioSeQuedaPorDondeSeCamino() {
        suelo.pintar("grava", 0, 0, 40, 6).pintar("pared", 15, 2, 25, 4);
        List<Tramo> calle = trazar(SueloFalso.andar(null, null, 1, 0.8, 39, 0.8));
        for (Tramo tramo : calle) {
            for (int i = 1; i < tramo.puntos().size(); i++) {
                assertTrue(suelo.seCamina(tramo.puntos().get(i - 1), tramo.puntos().get(i)));
            }
        }
    }

    // ---- Otro carril ----

    private static Punto punto(String nombre, double x, double z) {
        return new Punto(nombre, x, SueloFalso.Y, z);
    }

    private static List<Carril.Tramo> calle(double ancho, Punto... puntos) {
        var caminos = new Caminos(List.of(puntos), List.of(new Calle(List.of(puntos).stream().map(Punto::nombre).toList(), ancho, 0)));
        return Carril.tramos(caminos, puntos[0].mundo());
    }

    @Test
    void laSegundaPasadaEsOtroCarril() {
        suelo.pintar("grava", 0, 0, 60, 8).pintar("piedra", 0, 4, 60, 4);
        List<Carril.Tramo> tramos = calle(4, punto("calle_1", 1, 2), punto("calle_2", 59, 2));
        List<Huella> huellas = SueloFalso.andar(null, null, 59, 6.4, 1, 6.4);
        Carril carril = Carril.de(huellas, tramos, suelo);
        assertNotNull(carril);
        Franja orillas = carril.orillas(tramos.getFirst(), new Calzada(suelo, huellas));
        assertEquals(9, orillas.ancho(), 0.6);
        assertEquals(2.5, orillas.centro(), 0.4);
        assertEquals(List.of(List.of(tramos.getFirst().a(), tramos.getFirst().b())), carril.filas().stream()
                .map(fila -> fila.stream().sorted(java.util.Comparator.comparing(Punto::nombre)).toList()).toList());
    }

    @Test
    void unaCalleQueCruzaODetrasDeLasCasasEsOtra() {
        List<Carril.Tramo> tramos = calle(5, punto("a", 0, 2.5), punto("b", 60, 2.5));
        assertNull(Carril.de(SueloFalso.andar(null, null, 30, -20, 30, 20), tramos, suelo));
        suelo.pintar("pared", 0, 5, 60, 5);
        assertNull(Carril.de(SueloFalso.andar(null, null, 1, 7, 59, 7), tramos, suelo));
        assertNull(Carril.de(SueloFalso.andar(null, null, 1, 12, 59, 12), tramos, suelo));
    }

    @Test
    void lasCallesQueSeCruzanSeUnenSolas() {
        List<Carril.Tramo> tramos = calle(5, punto("a", 0, 2.5), punto("b", 60, 2.5));
        int[] numero = {0};
        var enlaces = new Enlaces(tramos, suelo, () -> "cruce_" + ++numero[0]);
        List<Tramo> calle = enlaces.unir(trazar(SueloFalso.andar(null, null, 30, -20, 30, 20)));
        assertEquals(1, enlaces.partidos().size());
        assertEquals(List.of("a", "cruce_1", "b"), enlaces.partidos().getFirst().stream().map(Huella::punto).toList());
        assertEquals("cruce_1", calle.getFirst().puntos().get(1).punto());
        // Junto a una punta se usa la que ya está, y la que empieza en la orilla de la calle también se une.
        enlaces = new Enlaces(tramos, suelo, () -> "nuevo");
        assertEquals("b", enlaces.unir(trazar(SueloFalso.andar(null, null, 59, -20, 59, 20))).getFirst().puntos().get(1).punto());
        assertEquals(0, enlaces.partidos().size());
        enlaces = new Enlaces(tramos, suelo, () -> "nuevo");
        assertEquals("nuevo", enlaces.unir(trazar(SueloFalso.andar("puerta", null, 20, 20, 20, 5)))
                .getLast().puntos().getLast().punto());
    }
}
