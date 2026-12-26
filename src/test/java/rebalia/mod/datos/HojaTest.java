package rebalia.mod.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Lo que el editor le hace a un archivo escrito a mano. */
class HojaTest {
    private static final String MARTA = """
            # La panadera de la esquina.
            nombre: Marta Olmo
            agenda: panadero  # abre temprano

            lugares:
              trabajo: horno
              cama: casa_1_cama
            apariencia: {genero: mujer, ropa: panadero}

            # Lo que dice.
            dialogo:
              saludo:
                texto: "¡Hola! 😀"
                opciones:
                  - {texto: "¿Pan?", hacer: [{dar: minecraft:bread}]}
                  # La despedida.
                  - {texto: Adiós.}
            """;

    @Test
    void sinCambiosSaleIgual() {
        assertEquals(MARTA.replace("panadero  #", "panadero #"), new Hoja(MARTA).texto());
    }

    /** Los archivos de la muestra y los ejemplos del LEEME dicen lo mismo después de pasar por el editor. */
    @Test
    void losArchivosDelModNoCambian() throws IOException {
        Path recursos = Path.of("src/main/resources/assets/rebalia_mod");
        try (Stream<Path> rutas = Files.walk(recursos.resolve("muestra"))) {
            for (Path ruta : rutas.filter(una -> una.toString().endsWith(".yml")).toList()) {
                String texto = Files.readString(ruta);
                assertEquals(texto.strip(), new Hoja(texto).texto().strip(), ruta.toString());
            }
        }
        List<String> ejemplos = Pattern.compile("```yaml\n(\\S.*?)```", Pattern.DOTALL)
                .matcher(Files.readString(recursos.resolve("LEEME.md"))).results().map(uno -> uno.group(1)).toList();
        for (String ejemplo : ejemplos) {
            assertEquals(ejemplo.strip(), new Hoja(ejemplo).texto().strip());
        }
    }

    @Test
    void cambiaSoloLoPedido() {
        var hoja = new Hoja(MARTA);
        hoja.escribir("Marta del Olmo", "nombre");
        hoja.escribir("Panadera: la mejor", "titulo");
        hoja.escribir("minecraft:bread", "mano");
        hoja.escribir("casa_2_cama", "lugares", "cama");
        hoja.escribir("#c68642", "apariencia", "piel", "color");
        hoja.escribir("¿Pan, {jugador}?", "dialogo", "saludo", "opciones", 0, "texto");
        assertEquals("""
                # La panadera de la esquina.
                nombre: Marta del Olmo
                titulo: "Panadera: la mejor"
                agenda: panadero # abre temprano

                lugares:
                  trabajo: horno
                  cama: casa_2_cama
                mano: minecraft:bread
                apariencia: {genero: mujer, ropa: panadero, piel: {color: "#c68642"}}

                # Lo que dice.
                dialogo:
                  saludo:
                    texto: "¡Hola! 😀"
                    opciones:
                      - {texto: "¿Pan, {jugador}?", hacer: [{dar: minecraft:bread}]}
                      # La despedida.
                      - {texto: Adiós.}
                """, hoja.texto());
    }

    @Test
    void lasListasCrecenSeMuevenYSeVacian() {
        var hoja = new Hoja("nombre: Ana\nfrases:\n  - Uno.\n");
        hoja.agregar("{si: {hora: 5:00-9:00}, texto: \"Dos.\"}", "frases");
        hoja.mover(1, 0, "frases");
        hoja.agregar("Hola.", "saludos");
        assertEquals("""
                nombre: Ana
                saludos:
                  - Hola.
                frases:
                  - {si: {hora: 5:00-9:00}, texto: "Dos."}
                  - Uno.
                """, hoja.texto());
        assertEquals("{hora: 5:00-9:00}", hoja.enUnaLinea("frases", 0, "si"));
        assertEquals(1, hoja.cuantos("frases", 0, "si"));
        hoja.quitar("frases", 1);
        hoja.quitar("frases", 0);
        assertEquals("nombre: Ana\nsaludos:\n  - Hola.\n", hoja.texto());
    }

    /** Una sola condición se escribe sin lista. Al agregar otra, se vuelve lista. */
    @Test
    void loSueltoSeVuelveLista() {
        var hoja = new Hoja("opciones:\n  - texto: x\n    si: {nivel: 5}\n");
        hoja.poner("{nivel: 6}", "opciones", 0, "si");
        hoja.agregar("{clima: lluvia}", "opciones", 0, "si");
        assertEquals("[{nivel: 6}, {clima: lluvia}]", hoja.enUnaLinea("opciones", 0, "si"));
        hoja.quitar("opciones", 0, "si", 1);
        hoja.quitar("opciones", 0, "si", 0);
        assertEquals("opciones:\n  - texto: x\n", hoja.texto());
    }

    @Test
    void unaAgendaCortaPuedeCrecer() {
        var hoja = new Hoja("nombre: Ana\nagenda:\n  # Todo el día\n  - {hora: 6:00, hacer: esperar, en: a} # aquí\n");
        hoja.envolver("horas", "agenda");
        hoja.poner("mercado:\n  - {hora: 8:00, hacer: pasear, en: a}", "agenda", "otros_dias");
        hoja.poner("fiesta", "agenda", "otros_dias", "fiesta");
        assertEquals("""
                nombre: Ana
                agenda:
                  horas:
                  # Todo el día
                    - {hora: 6:00, hacer: esperar, en: a} # aquí
                  otros_dias:
                    mercado:
                      - {hora: 8:00, hacer: pasear, en: a}
                    fiesta: fiesta
                """, hoja.texto());
    }

    @Test
    void ponerComillasSoloSiHacenFalta() {
        for (String texto : List.of("Marta Olmo", "minecraft:bread", "6:00", "sí", "10-40", "0.4")) {
            assertEquals(texto, Hoja.citar(texto));
        }
        for (String texto : List.of("Hola: qué tal", "*Ríe.*", "#rojo", "null", "", "- no", "a, b", "¿Qué \"tal\"?\n\\", "{npc}")) {
            var hoja = new Hoja("");
            hoja.escribir(texto, "a", "b");
            assertEquals(texto, new Hoja(hoja.texto()).texto("a", "b"), hoja.texto());
        }
    }

    @Test
    void losTextosLargosSeEscribenEnRenglones() {
        var hoja = new Hoja("""
                asunto: Hola # nota
                texto: "Uno\\nDos"
                hacer:
                  - {dar: minecraft:bread}
                """);
        String carta = "Querido {jugador}:\n\n  Con sangría, y: *dos puntos* # sin nota\n6:00\n";
        hoja.escribir(carta, "texto");
        assertEquals("""
                asunto: Hola # nota
                texto: |
                  Querido {jugador}:

                    Con sangría, y: *dos puntos* # sin nota
                  6:00
                hacer:
                  - {dar: minecraft:bread}
                """, hoja.texto());
        for (String texto : List.of(carta, "con espacio \nal final \n", "\n", "  empieza así\ny sigue", "uno\n\n\n", "a\n\n b")) {
            hoja.escribir(texto, "texto");
            assertEquals(texto, new Hoja(hoja.texto()).texto("texto"));
        }
    }

    @Test
    void loRotoNoSeEdita() {
        assertThrows(IllegalStateException.class, () -> new Hoja("a: [1, 2"));
        assertThrows(IllegalStateException.class, () -> new Hoja("- a\n- b\n"));
        assertThrows(IllegalStateException.class, () -> new Hoja("a: b").poner("{nivel: ", "si"));
    }
}
