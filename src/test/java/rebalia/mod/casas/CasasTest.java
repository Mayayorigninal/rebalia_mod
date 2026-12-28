package rebalia.mod.casas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Carpeta;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Faena;
import rebalia.mod.datos.Problema;
import rebalia.mod.datos.Punto;

/** Casas con cupo: qué puntos dan, cómo llegan a la calle y a quién le toca cada cama. */
class CasasTest {
    private static final String CALLE = "puntos:\n  plaza: [0.5, 64, 0.5]\n  fuente: [40.5, 64, 0.5]\ncaminos:\n  - {por: [plaza, fuente], ancho: 5}\n";
    private static final String CASAS = """
            casa_3:
              se_llama: la Casa 3
              caja: [[10, 63, 4], [18, 70, 12]]
              puertas: [[14, 64, 4]]
              camas: [[11, 64, 10], [13, 64, 10]]
              asientos: [[12, 64, 6]]
              pasillos:
                - [[14, 64, 3], [14, 64, 4], [14, 64, 6], [12, 64, 6]]
                - [[14, 64, 6], [13, 64, 10], [11, 64, 10]]
            horno:
              se_llama: la panadería
              puertas: [[24, 64, 4]]
              puestos:
                - {en: [22, 64, 8], mira: 180, de: herrero}
                - {en: [26, 64, 8], mira: 90, de: panadero}
            """;
    private static final String AGENDA = "agenda: [{hora: 6:00, hacer: trabajar, en: trabajo}, {hora: 12:00, hacer: comer, en: mesa}, {hora: 20:00, hacer: dormir, en: cama}]\n";

    @TempDir
    Path raiz;

    private Datos.Lectura leer(Map<String, String> archivos) throws IOException {
        for (var par : archivos.entrySet()) {
            Path archivo = raiz.resolve(par.getKey());
            Files.createDirectories(archivo.getParent());
            Files.writeString(archivo, par.getValue());
        }
        return Carpeta.leer(raiz, Catalogo.incluido(), Datos.VACIOS);
    }

    private static String npc(String nombre, String mas) {
        return "nombre: " + nombre + "\n" + AGENDA + mas;
    }

    private static List<String> lugares(Datos datos, String npc) {
        return datos.fichas().get(npc).pasos().stream().map(paso -> paso.puntos().getFirst()).toList();
    }

    @Test
    void bastaConDecirDondeViveYDondeTrabaja() throws IOException {
        var lectura = leer(Map.of("caminos/calle.yml", CALLE, "casas/centro.yml", CASAS,
                "npcs/ana.yml", npc("Ana", "vive: casa_3\ntrabaja: horno\n"),
                "npcs/beto.yml", npc("Beto", "vive: casa_3\ntrabaja: horno\nfaena: amasar\n")));
        assertEquals(List.of(), lectura.problemas());
        Datos datos = lectura.datos();
        // El horno es de quien sabe amasar, aunque Ana vaya antes. Ella aprende el oficio del puesto que quedó.
        assertEquals(List.of("horno_puesto_1", "casa_3", "casa_3_cama_2"), lugares(datos, "ana"));
        assertEquals(List.of("horno_puesto_2", "casa_3_asiento_1", "casa_3_cama_1"), lugares(datos, "beto"));
        assertEquals(Faena.MARTILLAR, datos.fichas().get("ana").pasos().stream().filter(paso -> paso.actividad() == Actividad.TRABAJAR).findFirst().orElseThrow().faena());
        assertEquals(List.of("ana", "beto"), datos.casas().vivenEn("casa_3"));
        assertEquals(List.of(), datos.casas().conCupo().stream().map(Casa::id).toList());
        assertEquals(180, datos.caminos().punto("horno_puesto_1").mira());
        assertEquals("la panadería", datos.caminos().punto("horno_puesto_1").seLlama());
        assertTrue(datos.caminos().punto("casa_3_puerta_1").estrecho() && datos.caminos().punto("casa_3_cama_1").techo());
    }

    /** De una cama a otra casa: por la puerta, a la calle y a la otra puerta. La calle escrita no cambia. */
    @Test
    void laCasaSeUneSolaALaCalle() throws IOException {
        Datos datos = leer(Map.of("caminos/calle.yml", CALLE, "casas/centro.yml", CASAS)).datos();
        var ruta = datos.caminos().ruta("casa_3_cama_1", "horno_puesto_1");
        assertNotNull(ruta);
        assertEquals(List.of("plaza", "fuente"), datos.caminos().tramos().stream().flatMap(tramo -> List.of(tramo[0].nombre(), tramo[1].nombre()).stream()).toList());
        Punto salida = datos.caminos().punto("casa_3_salida_1");
        assertEquals(14.5, salida.x(), 0.01);
        assertEquals(0.5, salida.z(), 0.01);
        assertEquals(5, datos.caminos().ancho("plaza", "casa_3_salida_1"));
        // 12.1 hasta la calle, 10 por ella sin volver a la esquina, y 8.5 hasta el horno.
        assertEquals(30.6, ruta.largo(), 0.5);
    }

    @Test
    void siLaCalleYaLlegaALaPuertaNoSeInventaOtra() throws IOException {
        String aMano = CALLE + "  - [fuente, casa_3_puerta_1]\n";
        Datos.Lectura lectura = leer(Map.of("caminos/calle.yml", aMano, "casas/centro.yml", CASAS));
        assertEquals(List.of(), lectura.problemas());
        assertEquals(null, lectura.datos().caminos().punto("casa_3_salida_1"));
        assertNotNull(lectura.datos().caminos().ruta("plaza", "casa_3_cama_2"));
    }

    /** Lo escrito a mano gana, y su cama ya no se le da a nadie más. */
    @Test
    void losLugaresEscritosGanan() throws IOException {
        Datos datos = leer(Map.of("caminos/calle.yml", CALLE, "casas/centro.yml", CASAS,
                "npcs/ana.yml", npc("Ana", "vive: casa_3\ntrabaja: horno\n"),
                "npcs/zoe.yml", npc("Zoe", "vive: casa_3\ntrabaja: horno\nlugares: {cama: casa_3_cama_1, trabajo: plaza}\n"))).datos();
        assertEquals("casa_3_cama_2", lugares(datos, "ana").getLast());
        assertEquals("casa_3_cama_1", lugares(datos, "zoe").getLast());
        assertEquals("plaza", lugares(datos, "zoe").getFirst());
    }

    @Test
    void avisaDeLoQueNoCuadra() throws IOException {
        Map<String, String> archivos = new TreeMap<>(Map.of("caminos/calle.yml", CALLE, "casas/centro.yml", CASAS));
        for (String nombre : List.of("ana", "beto", "carla")) {
            archivos.put("npcs/" + nombre + ".yml", npc(nombre, "vive: casa_3\ntrabaja: horno\n"));
        }
        archivos.put("npcs/dora.yml", npc("Dora", "vive: casa_4\ntrabaja: horno\n"));
        archivos.put("casas/lejos.yml", "cueva:\n  puertas: [[200, 64, 200]]\nsola:\n  se_llama: nada\n");
        var lectura = leer(archivos);
        List<String> dicho = lectura.problemas().stream().map(Problema::toString).toList();
        assertTrue(dicho.stream().anyMatch(uno -> uno.contains("viven 3 y hay 2 camas")), dicho.toString());
        assertTrue(dicho.stream().anyMatch(uno -> uno.contains("casa_4") && uno.contains("casa_3")), dicho.toString());
        assertTrue(dicho.stream().anyMatch(uno -> uno.contains("«sola» está vacía")), dicho.toString());
        // El archivo con un error no se usa, así que de «cueva» se habla cuando ya está bien.
        archivos.put("casas/lejos.yml", "cueva:\n  puertas: [[200, 64, 200]]\n");
        assertTrue(leer(archivos).problemas().stream().anyMatch(uno -> uno.toString().contains("ninguna calle pasa")), "cueva");
    }
}
