package rebalia.mod.dinero;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import org.junit.jupiter.api.Test;
import rebalia.mod.datos.Campos;
import rebalia.mod.datos.LectorYaml;
import rebalia.mod.datos.Problema;

class TiendaTest {
    private final List<Problema> problemas = new ArrayList<>();

    private Tienda leer(String texto) {
        return LectorDeTienda.leer("puesto", new Campos("tiendas/puesto.yml",
                LectorYaml.leer("tiendas/puesto.yml", texto, problemas::add), problemas::add));
    }

    @Test
    void seLeeUnaTienda() {
        Tienda tienda = leer("""
                nombre: El puesto
                tope: 50
                vende:
                  - {objeto: minecraft:bread, precio: 3}
                  - {objeto: minecraft:cake, precio: 40, hay: 2, surte: 1}
                compra:
                  - {objeto: minecraft:wheat, cantidad: 16, paga: 1, hasta: 4}
                """);
        assertEquals(List.of(), problemas);
        assertEquals(50, tienda.tope());
        assertEquals(Renglon.SIN_LIMITE, tienda.vende().get(0).hay());
        assertEquals(4, tienda.compra().getFirst().surte());
        assertEquals(tienda.vende().get(1), tienda.renglon("vende 1 minecraft:cake"));
    }

    @Test
    void cadaErrorDiceQueHacer() {
        for (String[] caso : new String[][] {
                {"vende: [{objeto: minecraft:bread}]", "falta «precio»"},
                {"vende: [{objeto: minecraft:bread, precio: 0.5}]", "entre 1 y"},
                {"vende: [{objeto: minecraft:bread, precio: 1.5}]", "«cantidad»"},
                {"vende: [{objeto: minecraft:bread, precio: -3}]", "entre 1 y"},
                {"vende: [{objeto: minecraft:bread, precio: 3, surte: 2}]", "junto a «hay»"},
                {"vende: [{objeto: minecraft:bread, precio: 3}, {objeto: minecraft:bread, precio: 4}]", "dos veces"},
                {"compra: [{objeto: \"#minecraft:logs\", paga: 3}]", "no una etiqueta"},
                {"compra: [{objeto: rebalia_mod:moneda_t2, paga: 3}]", "monedas"},
                {"vende: {objeto: minecraft:bread, precio: 3}", "es una lista"},
                {"vende: [minecraft:bread]", "una cosa con su precio"},
                {"vende: [{objeto: minecraft:bread, presio: 3}]", "precio"}}) {
            problemas.clear();
            leer(caso[0]);
            assertTrue(problemas.stream().anyMatch(uno -> uno.mensaje().contains(caso[1])), caso[0] + " → " + problemas);
        }
    }

    @Test
    void loQueSeAcabaSeVaSurtiendo() {
        Renglon pastel = leer("vende: [{objeto: minecraft:cake, precio: 40, hay: 10, surte: 3}]").vende().getFirst();
        var existencias = new Existencias(new HashMap<>(), () -> { });
        existencias.gastar("puesto", pastel, 8, 5);
        assertEquals(2, existencias.quedan("puesto", pastel, 5));
        assertEquals(5, existencias.quedan("puesto", pastel, 6));
        assertEquals(10, existencias.quedan("puesto", pastel, 400));
        assertEquals(2, existencias.quedan("puesto", pastel, 1), "regresar el reloj no surte");
        existencias.gastar("puesto", pastel, 5, 6);
        assertEquals(0, existencias.quedan("puesto", pastel, 6));
        assertEquals(3, existencias.quedan("puesto", pastel, 7));
        assertEquals(10, existencias.quedan("otra", pastel, 6), "cada tienda tiene lo suyo");
        existencias.surtir("puesto");
        assertEquals(10, existencias.quedan("puesto", pastel, 6));
    }

    @Test
    void losTopesSonPorDia() {
        var topes = new Topes();
        assertEquals(300, topes.queda("a", 300, 800, 1));
        topes.anotar("a", 300, 1);
        assertEquals(0, topes.queda("a", 300, 800, 1));
        assertEquals(300, topes.queda("b", 300, 800, 1));
        topes.anotar("b", 300, 1);
        assertEquals(200, topes.queda("c", 300, 800, 1));
        assertEquals(300, topes.queda("c", 300, Topes.SIN_TOPE, 1));
        assertEquals(200, topes.queda("c", Topes.SIN_TOPE, 800, 1));
        assertEquals(Long.MAX_VALUE, topes.queda("c", Topes.SIN_TOPE, Topes.SIN_TOPE, 1));
        assertEquals(300, topes.queda("a", 300, 800, 2));
        topes.anotar("a", 10, 2);
        assertEquals(790, topes.queda("b", Topes.SIN_TOPE, 800, 2));
    }
}
