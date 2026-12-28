package rebalia.mod.mente;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import rebalia.mod.datos.Reglas;

/** Enamorar a alguien trae consecuencias para algunos, y la tristeza que nadie consuela puede acabar mal. */
class AmoresTest {
    private static final String JUGADOR = "@00000000-0000-0000-0000-000000000001";
    private Comunidad pueblo;
    private Mente marta;
    private Mente bruno;
    private Mente nora;

    @BeforeEach
    void preparar() {
        pueblo = new Comunidad(new Calendario(), new Random(3));
        pueblo.usar(Reglas.delMod().costumbres());
        marta = llega("marta", Map.of("bruno", Lazo.nuevo(60, Parentesco.PAREJA, 0), "nora", Lazo.nuevo(50, Parentesco.HERMANOS, 0)));
        bruno = llega("bruno", Map.of("marta", Lazo.nuevo(60, Parentesco.PAREJA, 0)));
        nora = llega("nora", Map.of("marta", Lazo.nuevo(50, Parentesco.HERMANOS, 0)));
    }

    private Mente llega(String id, Map<String, Lazo> lazos) {
        Mente una = pueblo.llega(id, id, true, Caracter.de(Collections.nCopies(Rasgo.values().length, 50), Map.of()), lazos);
        una.adulto = true;
        return una;
    }

    private Interior con(Mente quien) {
        return new Interior(pueblo, quien, JUGADOR);
    }

    private void enamorar(Mente quien) {
        quien.mover(JUGADOR, new Lazo.Cambia(30, 20, 0, 0), pueblo.calendario);
        for (int i = 0; i < 20; i++) {
            con(quien).gusta(4);
        }
    }

    @Test
    void laParejaSeEnteraYSePoneCelosa() {
        pueblo.ver(persona -> persona.equals("marta") ? List.of("bruno") : List.of());
        enamorar(marta);
        assertEquals("tiene_pareja", con(marta).porAvisar());
        assertEquals("celos", con(bruno).porAvisar());
        assertTrue(bruno.aprecio(JUGADOR, pueblo.calendario) < -20, "" + bruno.aprecio(JUGADOR, pueblo.calendario));
        assertNull(con(nora).porAvisar());
        con(bruno).yaLeAviso("celos");
        assertNull(con(bruno).porAvisar(), "Lo dice una sola vez");
    }

    @Test
    void siNadieLoVeLaParejaNoSabe() {
        enamorar(marta);
        assertNull(con(bruno).porAvisar());
    }

    @Test
    void laFamiliaSeOponeYDespuesCede() {
        nora.mover(JUGADOR, new Lazo.Cambia(0, 0, -30, 0), pueblo.calendario);
        con(marta).sentir("platica");
        con(marta).gusta(10);
        assertEquals(5, con(marta).lazo().gusta(), 0.1);
        enamorar(marta);
        assertEquals("familia_opone", con(nora).porAvisar());
        con(nora).yaLeAviso("familia_opone");
        nora.mover(JUGADOR, new Lazo.Cambia(0, 0, 90, 0), pueblo.calendario);
        pueblo.amanece();
        assertEquals("familia_cede", con(nora).porAvisar());
    }

    @Test
    void sinConfianzaSeSeparan() {
        enamorar(marta);
        bruno.mover("marta", new Lazo.Cambia(0, -190, 0, 0), pueblo.calendario);
        for (int dia = 0; dia < 5; dia++) {
            assertTrue(marta.esFamilia("bruno"));
            pueblo.amanece();
        }
        assertFalse(marta.esFamilia("bruno") || bruno.esFamilia("marta"));
        assertEquals("separacion", bruno.sentimiento(pueblo.calendario).hecho());
        // Aunque los archivos se vuelvan a leer.
        Comunidad otra = Archivo.leer(Archivo.de(pueblo), new Random());
        assertTrue(otra.de("marta").separados.contains("bruno"));
        assertEquals(marta.avisos, otra.de("marta").avisos);
    }

    @Test
    void sePuedeApagar() {
        pueblo.limitar(new Limites(false, 0, 10, 30));
        pueblo.ver(persona -> List.of("bruno"));
        enamorar(marta);
        assertNull(con(marta).porAvisar());
        assertNull(con(bruno).porAvisar());
    }

    private String sufrir(int dias) {
        for (int dia = 0; dia < dias; dia++) {
            pueblo.calendario.avanzar(Calendario.DIA, List.of());
            marta.estres = 1000;
            String quien = pueblo.amanece();
            if (quien != null) {
                return quien + " " + dia;
            }
        }
        return null;
    }

    @Test
    void laTristezaMataPocoYSoloSiNadieConsuela() {
        assertNull(sufrir(300), "Marta no es mortal");
        marta.mortal = true;
        marta.enCrisis = 0;
        assertNull(sufrir(9));
        String quien = sufrir(300);
        assertTrue(quien.startsWith("marta "), quien);
        // Otra muerte así no puede pasar en un mes.
        assertNull(sufrir(29));
        con(marta).sentir("consuelo");
        assertEquals(0, marta.enCrisis);
    }
}
