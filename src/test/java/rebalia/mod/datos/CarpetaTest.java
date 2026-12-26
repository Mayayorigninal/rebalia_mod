package rebalia.mod.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import rebalia.mod.apariencia.Catalogo;

/** Un pueblo inventado en una carpeta temporal: se carga bien, y cada error se señala con su línea. */
class CarpetaTest {
    @TempDir
    Path raiz;

    @BeforeEach
    void unPuebloSano() throws IOException {
        escribir("caminos/pueblo.yml", """
                puntos:
                  plaza: {en: [0, 64, 0], radio: 4}
                  esquina: [20, 64, 0]
                  horno: {en: [20, 64, 15], mira: 180}
                  cuarto: {en: [0, 64, 30], estrecho: sí}
                caminos:
                  - [plaza, esquina, horno]
                  - [plaza, cuarto]
                """);
        escribir("agendas/panadero.yml", """
                variacion: 10
                horas:
                  - {hora: 5:00, hacer: trabajar, en: trabajo, mano: minecraft:bread}
                  - {hora: 13:30, hacer: pasear, en: [plaza, esquina], pausa: 5-20}
                  - {hora: 21:00, hacer: dormir, en: casa}
                """);
        escribir("npcs/marta.yml", """
                nombre: Marta
                titulo: Panadera
                agenda: panadero
                lugares: {trabajo: horno, casa: cuarto}
                apariencia:
                  genero: mujer
                  ropa: panadero/2
                  pelo: {base: 1, flequillo: 7, color: castano}
                """);
    }

    private void escribir(String archivo, String texto) throws IOException {
        Path ruta = raiz.resolve(archivo);
        Files.createDirectories(ruta.getParent());
        Files.writeString(ruta, texto);
    }

    private Datos.Lectura leer() {
        return Carpeta.leer(raiz, Catalogo.incluido(), Datos.VACIOS);
    }

    private static void assertProblema(Datos.Lectura lectura, String archivo, int linea, String fragmento) {
        assertTrue(lectura.problemas().stream().anyMatch(p -> p.archivo().equals(archivo) && p.linea() == linea
                && p.mensaje().contains(fragmento)), () -> "Se esperaba «" + fragmento + "» y salió: " + lectura.problemas());
    }

    @Test
    void seCargaTodo() {
        var lectura = leer();
        assertEquals(List.of(), lectura.problemas());
        Ficha marta = lectura.datos().fichas().get("marta");
        assertEquals("Panadera", marta.titulo());
        assertEquals(List.of("13:30", "21:00", "5:00"), marta.pasos().stream().map(p -> Hora.deTicks(p.hora())).toList());
        assertEquals(List.of("horno"), marta.pasos().stream()
                .filter(p -> p.actividad() == Actividad.TRABAJAR).findFirst().orElseThrow().puntos());
        assertEquals("ropa/mujer/panadero/2", marta.apariencia().ropa());
        assertEquals(List.of("pelo/base/1", "pelo/flequillo/7"), marta.apariencia().pelo());
        assertEquals(35.0, lectura.datos().caminos().ruta("plaza", "horno").largo());
        assertTrue(lectura.datos().caminos().punto("cuarto").estrecho());
    }

    @Test
    void unCampoMalEscritoDiceDondeYComoCorregirlo() throws IOException {
        escribir("npcs/marta.yml", """
                nombre: Marta
                agneda: panadero
                """);
        var lectura = leer();
        assertProblema(lectura, "npcs/marta.yml", 1, "falta «agenda»");
        assertProblema(lectura, "npcs/marta.yml", 2, "¿Quisiste decir «agenda»?");
        assertTrue(lectura.datos().fichas().isEmpty());
    }

    @Test
    void losErroresDeCadaTipoSeSenalan() throws IOException {
        escribir("agendas/panadero.yml", """
                horas:
                  - {hora: 25:00, hacer: trabajar, en: trabajo}
                  - {hora: 9:00, hacer: trabjar, en: trabajo}
                  - {hora: 21:00, hacer: dormir, en: [a, b]}
                """);
        escribir("caminos/pueblo.yml", """
                puntos:
                  plaza: [0, 64]
                  horno: [1, 64, 2]
                caminos:
                  - [horno, plasa]
                """);
        var lectura = leer();
        assertProblema(lectura, "agendas/panadero.yml", 2, "no es una hora");
        assertProblema(lectura, "agendas/panadero.yml", 3, "¿Quisiste decir «trabajar»?");
        assertProblema(lectura, "agendas/panadero.yml", 4, "solo «pasear»");
        assertProblema(lectura, "caminos/pueblo.yml", 2, "tres números");
        assertProblema(lectura, "npcs/marta.yml", 3, "no existe la agenda");
    }

    @Test
    void unLugarQueFaltaDiceComoAgregarlo() throws IOException {
        escribir("npcs/marta.yml", """
                nombre: Marta
                agenda: panadero
                lugares: {trabajo: orno}
                """);
        var lectura = leer();
        assertProblema(lectura, "npcs/marta.yml", 3, "¿Quisiste decir «horno»?");
        assertProblema(lectura, "npcs/marta.yml", 3, "Escribe «lugares: {casa: nombre_del_punto}»");
    }

    @Test
    void elYamlRotoDiceLaLinea() throws IOException {
        escribir("npcs/marta.yml", "nombre: Marta\nagenda: [panadero\nlugares: {}\n");
        assertTrue(leer().problemas().stream().anyMatch(p -> p.linea() > 0 && p.mensaje().contains("mal escrito")));
        escribir("npcs/marta.yml", "nombre: Marta\nlugares:\n\t- casa\n");
        assertTrue(leer().problemas().stream().anyMatch(p -> p.mensaje().contains("tabuladores")));
    }

    @Test
    void unArchivoRotoConservaSuVersionAnterior() throws IOException {
        Datos sanos = leer().datos();
        escribir("npcs/marta.yml", "nombre: [\n");
        var lectura = Carpeta.leer(raiz, Catalogo.incluido(), sanos);
        assertEquals(1, lectura.graves());
        assertEquals("Marta", lectura.datos().fichas().get("marta").nombre());
        // Y al borrarlo sí desaparece.
        Files.delete(raiz.resolve("npcs/marta.yml"));
        assertTrue(Carpeta.leer(raiz, Catalogo.incluido(), lectura.datos()).datos().fichas().isEmpty());
    }

    @Test
    void sinCaminoEsSoloUnAviso() throws IOException {
        escribir("caminos/pueblo.yml", """
                puntos:
                  plaza: [0, 64, 0]
                  esquina: [20, 64, 0]
                  horno: [20, 64, 15]
                  cuarto: [0, 64, 30]
                caminos:
                  - [plaza, esquina, horno]
                """);
        var lectura = leer();
        assertEquals(0, lectura.graves());
        assertProblema(lectura, "npcs/marta.yml", 0, "no hay camino marcado");
        assertNotNull(lectura.datos().fichas().get("marta"));
    }

    @Test
    void laMismaPersonaSaleSiempreIgual() throws IOException {
        escribir("npcs/leo.yml", "nombre: Leo\nagenda: panadero\nlugares: {trabajo: horno, casa: cuarto}\n");
        var una = leer().datos().fichas().get("leo").apariencia();
        assertEquals(una, leer().datos().fichas().get("leo").apariencia());
        assertTrue(una.ropa().contains("panadero"), una.ropa());
    }

    @Test
    void lasHorasSeConvierten() {
        assertEquals(0, Hora.aTicks("6:00"));
        assertEquals(500, Hora.aTicks("06:30"));
        assertEquals(18000, Hora.aTicks("0:00"));
        assertEquals(-1, Hora.aTicks("24:00"));
        assertEquals("6:30", Hora.deTicks(500));
        assertEquals("5:59", Hora.deTicks(23999));
    }

    @Test
    void elEjemploDelLeemeFunciona() throws IOException {
        String leeme = Files.readString(Path.of("src/main/resources/assets/rebalia_mod/LEEME.md"));
        List<String> ejemplos = Pattern.compile("```yaml\n(.*?)```", Pattern.DOTALL).matcher(leeme).results()
                .map(resultado -> resultado.group(1)).toList();
        Files.delete(raiz.resolve("caminos/pueblo.yml"));
        escribir("caminos/puerto.yml", ejemplos.get(0));
        escribir("agendas/panadero.yml", ejemplos.get(1));
        escribir("npcs/marta.yml", ejemplos.get(2));
        var lectura = leer();
        assertEquals(List.of(), lectura.problemas());
        assertEquals("Marta Olmo", lectura.datos().fichas().get("marta").nombre());
        for (String oficio : Catalogo.incluido().oficios()) {
            assertTrue(leeme.contains(oficio), "El LEEME no menciona la ropa de " + oficio);
        }
    }
}
