package rebalia.mod.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import rebalia.mod.apariencia.Catalogo;

/** Sacar muchos ciudadanos de uno solo, cada quien con su nombre, su cara y su casa. */
class PlantillaTest {
    private static final String MARTA = """
            # La primera del pueblo.
            nombre: Marta
            id: la_marta
            agenda: diaria
            lugares: {cama: casa_1_cama_1, mesa: casa_1_mesa_1, trabajo: horno_1}
            apariencia: {genero: mujer, ropa: panadero, estatura: 1.05, pelo: {color: rubio}}
            dialogo: {saludo: {texto: Hola}}
            """;

    @TempDir
    Path raiz;
    private Guardador guardador;
    private Datos datos;

    @BeforeEach
    void unPueblo() throws IOException {
        for (String carpeta : new String[] {"caminos", "agendas", "npcs"}) {
            Files.createDirectories(raiz.resolve(carpeta));
        }
        var puntos = new StringBuilder("puntos:\n  horno_1: [0, 64, 0]\n");
        var calles = new StringBuilder("caminos:\n");
        for (int casa = 1; casa <= 11; casa++) {
            for (String lugar : new String[] {"_cama_1", "_cama_2", "_mesa_1"}) {
                puntos.append("  casa_").append(casa).append(lugar).append(": [").append(casa * 10).append(", 64, ").append(lugar.length()).append("]\n");
                calles.append("  - [horno_1, casa_").append(casa).append(lugar).append("]\n");
            }
        }
        Files.writeString(raiz.resolve("caminos/a.yml"), puntos.toString() + calles);
        Files.writeString(raiz.resolve("agendas/diaria.yml"), """
                horas:
                  - {hora: 6:00, hacer: comer, en: mesa}
                  - {hora: 8:00, hacer: trabajar, en: trabajo}
                  - {hora: 21:00, hacer: dormir, en: cama}
                """);
        Files.writeString(raiz.resolve("npcs/marta.yml"), MARTA);
        guardador = new Guardador(raiz, Catalogo.incluido(), 3);
        datos = Carpeta.leer(raiz, Catalogo.incluido(), Datos.VACIOS).datos();
    }

    private Plantilla.Sacados sacar(int cuantos, Plantilla.Ropa ropa, boolean mezclados) {
        return new Plantilla("npcs/marta.yml", MARTA, datos, new Random(4)).sacar(new Plantilla.Pedido(cuantos, ropa, mezclados));
    }

    @Test
    void cadaQuienTieneSuNombreSuCaraYSuCasa() throws IOException {
        var sacados = sacar(20, Plantilla.Ropa.DEL_OFICIO, true);
        assertEquals(20, sacados.archivos().size());
        assertEquals(0, sacados.sinCama());
        var resultado = guardador.guardarJuntos(sacados.archivos(), "Ana", datos);
        assertEquals(List.of(), resultado.problemas());
        datos = resultado.lectura().datos();
        assertEquals(21, datos.fichas().size());
        Set<String> camas = new HashSet<>();
        Set<Object> caras = new HashSet<>();
        Set<String> nombres = new HashSet<>();
        int mujeres = 0;
        for (Ficha ficha : datos.fichas().values()) {
            var pasos = ficha.jornada().pasos();
            String cama = pasos.get(2).puntos().getFirst();
            assertTrue(camas.add(cama), "Nadie más duerme en " + cama);
            assertEquals(cama.replaceFirst("_cama_\\d", "_mesa_1"), pasos.get(0).puntos().getFirst(), "Come en su casa");
            assertEquals("horno_1", pasos.get(1).puntos().getFirst(), "Trabaja donde todos");
            assertTrue(ficha.apariencia().ropa().contains("/panadero/"));
            caras.add(ficha.apariencia());
            nombres.add(ficha.nombre());
            mujeres += ficha.apariencia().mujer() ? 1 : 0;
        }
        assertEquals(21, caras.size());
        assertEquals(21, nombres.size());
        assertTrue(mujeres > 4 && mujeres < 17, "Hay de los dos: " + mujeres);
        // Primero se llenan las casas de números más chicos: la 2 antes que la 10.
        assertTrue(camas.contains("casa_10_cama_2") && !camas.contains("casa_11_cama_2"), camas.toString());
        assertTrue(sacados.archivos().values().iterator().next().startsWith("# La primera del pueblo."), "Conserva lo demás");
    }

    @Test
    void avisaSiFaltanCamas() {
        var sacados = sacar(25, Plantilla.Ropa.IGUAL, false);
        assertEquals(4, sacados.sinCama());
        assertEquals(25, new HashSet<>(sacados.nombres()).size());
        assertTrue(guardar(sacados));
        String ropa = datos.fichas().get("la_marta").apariencia().ropa();
        assertTrue(datos.fichas().values().stream().allMatch(uno -> uno.apariencia().mujer() && uno.apariencia().ropa().equals(ropa)));
    }

    private boolean guardar(Plantilla.Sacados sacados) {
        try {
            var resultado = guardador.guardarJuntos(sacados.archivos(), "Ana", datos);
            datos = resultado.fin() == Guardador.Fin.GUARDADO ? resultado.lectura().datos() : datos;
            return resultado.fin() == Guardador.Fin.GUARDADO;
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    @Test
    void oQuedanTodosONinguno() throws IOException {
        var archivos = new HashMap<>(sacar(3, Plantilla.Ropa.CUALQUIERA, true).archivos());
        archivos.put("npcs/malo.yml", "nombre: Malo\n");
        assertEquals(Guardador.Fin.RECHAZADO, guardador.guardarJuntos(archivos, "Ana", datos).fin());
        for (String archivo : archivos.keySet()) {
            assertFalse(Files.exists(raiz.resolve(archivo)));
        }
        assertThrows(IllegalArgumentException.class, () -> guardador.guardarJuntos(Map.of("../fuera.yml", "x"), "Ana", datos));
        assertThrows(IllegalArgumentException.class, () -> new Plantilla("npcs/nadie.yml", "", datos, new Random()));
    }
}
