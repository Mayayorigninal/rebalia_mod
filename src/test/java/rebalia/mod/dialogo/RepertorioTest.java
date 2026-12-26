package rebalia.mod.dialogo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import rebalia.mod.datos.Campos;
import rebalia.mod.datos.LectorYaml;
import rebalia.mod.datos.Problema;

/** Lo que alguien dice sin que le hablen: cómo se lee y cómo elige. */
class RepertorioTest {
    private final List<Problema> problemas = new ArrayList<>();
    private final ContextoFalso mundo = new ContextoFalso();

    private Repertorio leer(String texto) {
        problemas.clear();
        var campos = new Campos("x.yml", LectorYaml.leer("x.yml", texto, problemas::add), problemas::add);
        Repertorio leido = LectorDeRepertorio.leer("x", campos);
        campos.cerrar();
        return leido;
    }

    private String elige(Repertorio repertorio, Dichas dichas, long ahora) {
        var frase = Dichas.elegir(repertorio.frases(), mundo, una -> !dichas.recuerda(una.clave(), ahora));
        if (frase == null) {
            return null;
        }
        dichas.anotar(frase.clave(), ahora);
        return frase.texto();
    }

    @Test
    void dicePrimeroLoQueMasVieneAlCasoYNoSeRepite() {
        Repertorio repertorio = leer("""
                frases:
                  - Bonito día.
                  - {si: {clima: lluvia}, texto: ["¡Me empapo!", "¡La ropa tendida!"]}
                  - {si: [{clima: lluvia}, {haciendo: trabajar}], texto: El trigo ya la pedía.}
                  - {si: {clima: tormenta}, texto: ¡Un rayo!}
                """);
        assertEquals(List.of(), problemas);
        mundo.clima = "lluvia";
        var dichas = new Dichas(100);
        assertEquals("El trigo ya la pedía.", elige(repertorio, dichas, 0));
        assertEquals("¡Me empapo!", elige(repertorio, dichas, 10));
        assertEquals("¡La ropa tendida!", elige(repertorio, dichas, 20));
        assertEquals("Bonito día.", elige(repertorio, dichas, 30));
        assertNull(elige(repertorio, dichas, 40), "Antes callado que repetido");
        assertEquals("El trigo ya la pedía.", elige(repertorio, dichas, 101));
    }

    @Test
    void lasCharlasTienenTurnosYPuedenSerConAlguien() {
        Repertorio repertorio = leer("""
                saludos: ["Hola, {jugador}."]
                charlas:
                  - ["Te ves cansado, {vecino}.", "Dormí mal."]
                  - si: {hora: 6:00-12:00}
                    con: bruno
                    lineas: ["¿Y el pan?", "Ya sale.", "Eso dijiste ayer."]
                """);
        assertEquals(List.of(), problemas);
        assertEquals(2, repertorio.charlas().get(0).lineas().size());
        assertEquals(List.of("bruno"), repertorio.charlas().get(1).con());
        assertEquals("bruno", repertorio.menciones().de(Menciones.Tipo.NPC).findFirst().orElseThrow().nombre());
    }

    @Test
    void losErroresDicenComoSeArreglan() {
        unSolo("frases: Hola", "es una lista", true);
        unSolo("frases: [{si: {nivel: 3}}]", "falta «texto»", true);
        unSolo("charlas: [[Hola]]", "al menos dos frases", true);
        unSolo("charlas: [Hola]", "aquí van campos con nombre", true);
        unSolo("saludos: [{texto: Hola, su: {nivel: 3}}]", "no conozco el campo «su». ¿Quisiste decir «si»?", true);
        unSolo("frases: ['Hola, {vecino}']", "no conozco «{vecino}»", false);
        unSolo("frases: ['" + "a".repeat(100) + "']", "tiene 100 letras", false);
    }

    private void unSolo(String texto, String fragmento, boolean grave) {
        leer(texto);
        assertTrue(problemas.stream().anyMatch(uno -> uno.mensaje().contains(fragmento) && uno.grave() == grave),
                () -> texto + ": " + problemas);
    }
}
