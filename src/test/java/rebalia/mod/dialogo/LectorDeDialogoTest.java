package rebalia.mod.dialogo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import rebalia.mod.datos.Campos;
import rebalia.mod.datos.LectorYaml;
import rebalia.mod.datos.Problema;

/** Cada error se señala con su línea y dice cómo se arregla. */
class LectorDeDialogoTest {
    private static List<Problema> problemas(String texto) {
        List<Problema> problemas = new ArrayList<>();
        var campos = new Campos("x.yml", LectorYaml.leer("x.yml", texto, problemas::add), problemas::add);
        LectorDeDialogo.leer("x", campos);
        campos.cerrar();
        return problemas;
    }

    private static void unSolo(boolean grave, int linea, String fragmento, String texto) {
        List<Problema> problemas = problemas(texto);
        assertEquals(1, problemas.size(), problemas::toString);
        Problema unico = problemas.getFirst();
        assertTrue(unico.mensaje().contains(fragmento), unico::toString);
        assertEquals(linea, unico.linea(), unico::toString);
        assertEquals(grave, unico.grave(), unico::toString);
    }

    /** Una parte con una sola opción, que va en la línea 4. */
    private static String opcion(String campos) {
        return "dialogo:\n  saludo:\n    texto: Hola\n    opciones: [{texto: x, " + campos + "}]\n";
    }

    @Test
    void losErroresMasComunes() {
        unSolo(true, 4, "no existe la parte «regallo». ¿Quisiste decir «regalo»?", """
                dialogo:
                  saludo:
                    texto: Hola
                    opciones: [{texto: x, ir_a: regallo}, {texto: y, ir_a: regalo}]
                  regalo: {texto: Toma}
                """);
        unSolo(true, 4, "no conozco la condición «recuerdo»", opcion("si: {recuerdo: pan}"));
        unSolo(true, 4, "no conozco la acción «entregar»", opcion("hacer: [{entregar: pan}]"));
        unSolo(true, 4, "aquí hay dos cosas, «nivel» y «zona»", opcion("si: {nivel: 3, zona: plaza}"));
        unSolo(true, 4, "no conozco el campo «cantida». ¿Quisiste decir «cantidad»?",
                opcion("hacer: [{dar: minecraft:bread, cantida: 3}]"));
        unSolo(true, 4, "como «20 horas reales»", opcion("una_vez: pan, cada: 10 minutos"));
        unSolo(true, 4, "«hora» va de una hora a otra", opcion("si: {hora: 6:00}"));
        unSolo(true, 4, "«clima» no puede ser «lluvioso»", opcion("si: {clima: lluvioso}"));
        unSolo(true, 4, "a «cada» le falta «una_vez»", opcion("cada: 1 dia"));
        unSolo(true, 4, "usa «ir_a» o «cerrar», no los dos", opcion("ir_a: saludo, cerrar: sí"));
        unSolo(true, 2, "falta «texto», lo que dice", "dialogo:\n  saludo: {opciones: [{texto: x}]}\n");
        unSolo(true, 1, "«dialogo» lleva sus partes", "dialogo: []\n");
        unSolo(true, 1, "caben 9 opciones y hay 10",
                "dialogo: {a: {texto: x, opciones: [" + "{texto: x},".repeat(10) + "]}}");
        assertTrue(problemas("entrada: [{ir_a: inicio}]\ndialogo: {a: {texto: x}}").getFirst().mensaje()
                .contains("«entrada» no puede llevar a «inicio»"));
    }

    @Test
    void losAvisosNoImpidenUsarlo() {
        unSolo(false, 3, "nada lleva a la parte «suelta»", "dialogo:\n  a: {texto: x}\n  suelta: {texto: y}\n");
        unSolo(false, 1, "no conozco «{nombre}»", "dialogo: {a: {texto: 'Hola, {nombre}'}}");
        unSolo(false, 1, "cuando ninguna se cumpla, no dirá nada",
                "entrada: [{si: {nivel: 3}, ir_a: a}]\ndialogo: {a: {texto: x}}");
        unSolo(false, 3, "nunca llegará a esta regla", """
                entrada:
                  - ir_a: a
                  - ir_a: b
                dialogo: {a: {texto: x, ir_a: b}, b: {texto: x}}
                """);
        unSolo(false, 4, "este «motivo» nunca se verá", opcion("motivo: No"));
        unSolo(false, 1, "«quitar» va mejor en la opción",
                "dialogo: {a: {texto: x, al_entrar: {hacer: {quitar: minecraft:egg}}}}");
    }
}
