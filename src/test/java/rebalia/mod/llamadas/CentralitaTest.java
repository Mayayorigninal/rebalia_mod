package rebalia.mod.llamadas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CentralitaTest {
    private static final UUID ANA = new UUID(1, 1);
    private static final UUID BETO = new UUID(1, 2);
    private static final UUID CARO = new UUID(1, 3);
    private static final UUID DANI = new UUID(1, 4);
    private static final Map<UUID, String> NOMBRES = Map.of(ANA, "Ana", BETO, "Beto", CARO, "Caro", DANI, "Dani");

    /** Lo último que vio cada quien, como «EN_LLAMADA Beto colgó». */
    private final Map<UUID, String> ve = new HashMap<>();
    private final Centralita centralita = new Centralita((para, llamada, fase, dicho) -> ve.put(para, (fase + " " + dicho).strip()));

    private String marcar(UUID de, UUID a, long ahora) {
        return centralita.marcar(de, NOMBRES.get(de), a, NOMBRES.get(a), 3, ahora);
    }

    private void contestar(UUID quien, boolean si, long ahora) {
        centralita.contestar(quien, centralita.de(quien).id(), si, ahora);
    }

    private void hablan(UUID uno, UUID otro) {
        assertNull(marcar(uno, otro, 0));
        contestar(otro, true, 1000);
    }

    @Test
    void unaLlamadaDePrincipioAFin() {
        assertNull(marcar(ANA, BETO, 0));
        assertEquals("SUENA", ve.get(ANA));
        assertEquals("ENTRA", ve.get(BETO));
        assertTrue(centralita.companeros(BETO).isEmpty(), "A quien no ha contestado no se le ve");
        contestar(BETO, true, 2000);
        assertEquals("EN_LLAMADA", ve.get(ANA));
        assertEquals("EN_LLAMADA", ve.get(BETO));
        assertEquals(3, centralita.de(ANA).segundos(5000));
        assertEquals(ANA, centralita.de(ANA).desde(ANA).getFirst().quien());
        assertEquals(BETO, centralita.de(ANA).desde(BETO).getFirst().quien());
        contestar(BETO, false, 6000);
        assertEquals("TERMINO Beto colgó", ve.get(ANA));
        assertEquals("TERMINO", ve.get(BETO));
        assertTrue(centralita.todas().isEmpty());
    }

    @Test
    void nadieContesta() {
        marcar(ANA, BETO, 0);
        centralita.tick(Centralita.SUENA);
        assertEquals("SUENA", ve.get(ANA));
        centralita.tick(Centralita.SUENA + 1);
        assertEquals("TERMINO Beto no contestó", ve.get(ANA));
        marcar(ANA, BETO, 0);
        contestar(BETO, false, 1);
        assertEquals("TERMINO Beto rechazó la llamada", ve.get(ANA));
        // Quien llamó se arrepintió: al otro le queda la llamada perdida.
        marcar(ANA, BETO, 0);
        contestar(ANA, false, 1);
        assertEquals("TERMINO Llamada perdida", ve.get(BETO));
        assertTrue(centralita.todas().isEmpty());
    }

    @Test
    void cabenLosQueCaben() {
        assertNotNull(marcar(ANA, ANA, 0));
        hablan(ANA, BETO);
        assertEquals("Beto ya está en esta llamada", marcar(ANA, BETO, 0));
        assertEquals("Ana está en otra llamada", marcar(CARO, ANA, 0));
        assertNull(marcar(BETO, CARO, 2000));
        assertEquals("Primero contesta o rechaza la que está sonando", marcar(CARO, DANI, 0));
        assertEquals("En una llamada caben 3 personas", marcar(ANA, DANI, 0));
        contestar(CARO, true, 3000);
        assertEquals(2, centralita.companeros(CARO).size());
        // Si uno se va, los otros dos siguen.
        centralita.sacar(ANA, "Ana se fue");
        assertEquals("EN_LLAMADA Ana se fue", ve.get(BETO));
        assertEquals(1, centralita.companeros(CARO).size());
    }

    @Test
    void elVideoRealTieneTope() {
        hablan(ANA, BETO);
        hablan(CARO, DANI);
        centralita.poner(ANA, true, Video.REAL, "", 1);
        centralita.poner(BETO, false, Video.REAL, "perro", 1);
        assertEquals(Video.REAL, centralita.de(BETO).una(BETO).video());
        assertEquals("perro", centralita.de(ANA).una(BETO).filtro());
        centralita.poner(CARO, true, Video.REAL, "", 1);
        assertEquals(Video.LIGERO, centralita.de(CARO).una(CARO).video());
        assertTrue(ve.get(CARO).contains("ligero"), ve.get(CARO));
        // Al terminar la primera, ya cabe.
        centralita.sacar(ANA, "");
        centralita.poner(CARO, true, Video.REAL, "", 1);
        assertEquals(Video.REAL, centralita.de(CARO).una(CARO).video());
    }

    @Test
    void unNumeroViejoNoCuelgaLaNueva() {
        hablan(ANA, BETO);
        int vieja = centralita.de(ANA).id();
        contestar(ANA, false, 0);
        marcar(ANA, BETO, 0);
        centralita.contestar(BETO, vieja, true, 0);
        assertEquals("ENTRA", ve.get(BETO));
        centralita.contestar(CARO, vieja, true, 0);
        assertNull(centralita.de(CARO));
    }
}
