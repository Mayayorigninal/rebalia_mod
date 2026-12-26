package rebalia.mod.dialogo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import rebalia.mod.datos.Campos;
import rebalia.mod.datos.LectorYaml;
import rebalia.mod.datos.Problema;

class CartasTest {
    private static final Instante LUNES = new Instante(20_000, 0, 0);
    private static final Instante MARTES = new Instante(24_000, 0, 0);

    private final List<Problema> problemas = new ArrayList<>();

    private Carta leer(String texto) {
        return LectorDeCarta.leer("una", new Campos("cartas/una.yml", LectorYaml.leer("cartas/una.yml", texto, problemas::add), problemas::add));
    }

    @Test
    void llegaAlAmanecerDelDiaQueToca() {
        var cartas = new Cartas();
        assertTrue(cartas.enviar("gracias", "marta", 1, LUNES));
        assertEquals(List.of(), cartas.llegaron(LUNES));
        assertNull(cartas.buscar(1, LUNES), "Se pudo abrir antes de que llegara");
        assertEquals(1, cartas.llegaron(MARTES).size());
        assertNotNull(cartas.buscar(1, MARTES));
    }

    @Test
    void laMismaNoSeMandaDosVecesHastaQueSeLee() {
        var cartas = new Cartas();
        cartas.enviar("gracias", "marta", 0, LUNES);
        assertFalse(cartas.enviar("gracias", "marta", 0, LUNES));
        assertTrue(cartas.enviar("gracias", "teo", 0, LUNES), "La de otro NPC es otra carta");
        cartas.yaSeLeyo(cartas.buscar(1, LUNES));
        assertTrue(cartas.enviar("gracias", "marta", 0, LUNES));
        cartas.tirar(cartas.buscar(1, LUNES));
        assertEquals(List.of(3, 2), cartas.llegaron(LUNES).stream().map(Cartas.Sobre::numero).toList());
    }

    @Test
    void alLlenarseSeTiraLaMasViejaQueYaLeyo() {
        var cartas = new Cartas();
        for (int i = 1; i <= Cartas.MAXIMO; i++) {
            cartas.enviar("carta" + i, "marta", 0, LUNES);
        }
        cartas.yaSeLeyo(cartas.buscar(7, LUNES));
        cartas.enviar("otra", "marta", 0, LUNES);
        assertEquals(Cartas.MAXIMO, cartas.todas().size());
        assertNull(cartas.buscar(7, LUNES));
        assertNotNull(cartas.buscar(1, LUNES));
    }

    @Test
    void loQueTraeEsperaSiPasaDelTope() {
        var carta = leer("asunto: Tu parte\ntexto: Aquí va.\nhacer: [{pagar: 40}, {iniciar_mision: faro}]\n");
        assertEquals(List.of(), problemas);
        var ana = new ContextoFalso();
        ana.porPagarle = 30;
        assertNotNull(carta.recibir(ana));
        assertEquals(0, ana.monedas);
        assertEquals(List.of(), ana.hechos);
        ana.porPagarle = 40;
        assertNull(carta.recibir(ana));
        assertEquals(40, ana.monedas);
        assertEquals(List.of("faro activa"), ana.hechos);
    }

    @Test
    void unaCartaNoCobra() {
        leer("asunto: Cuenta\ntexto: Debes.\nhacer: [{cobrar: 40}]\n");
        assertEquals(1, problemas.size());
        assertTrue(problemas.getFirst().mensaje().contains("no «cobrar»"));
    }
}
