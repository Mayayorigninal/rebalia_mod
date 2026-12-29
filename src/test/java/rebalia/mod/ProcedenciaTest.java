package rebalia.mod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Falla si un archivo viene de otro proyecto y procedencia.csv no lo dice. */
class ProcedenciaTest {
    private static final Path RAIZ = Path.of("").toAbsolutePath();
    private static final String ENCABEZADO = "archivo;proyecto;licencia;original;version;fecha;cambios";
    private static final Set<String> LICENCIAS =
            Set.of("GPL-3.0-only", "LGPL-3.0-only", "MIT", "Apache-2.0", "CC0-1.0", "propio");
    private static final Pattern MARCA = Pattern.compile("^\\s*(//|\\*|/\\*+|#)\\s*Origen:", Pattern.MULTILINE);
    private static final Pattern PAQUETE_AJENO =
            Pattern.compile("net\\.conczin|markusbordihn|lightman314|durdeuvlad|jasdewstarfield|seymourimadeit");

    private record Fila(String archivo, String proyecto, String licencia, String original,
                        String version, String fecha, String cambios) {
    }

    @Test
    void cadaFilaEstaCompletaYSuArchivoExiste() throws IOException {
        List<String> errores = new ArrayList<>();
        String creditos = Files.readString(RAIZ.resolve("CREDITOS.md"));
        for (Fila fila : filas()) {
            if (!Files.isRegularFile(RAIZ.resolve(fila.archivo()))) {
                errores.add(fila.archivo() + ": el archivo no existe");
            }
            if (!LICENCIAS.contains(fila.licencia())) {
                errores.add(fila.archivo() + ": licencia no permitida: " + fila.licencia());
            }
            if (!fila.fecha().matches("\\d{4}-\\d{2}-\\d{2}")) {
                errores.add(fila.archivo() + ": la fecha debe ser AAAA-MM-DD");
            }
            if (fila.cambios().isBlank()) {
                errores.add(fila.archivo() + ": falta decir qué se cambió");
            }
            boolean esPropio = fila.licencia().equals("propio");
            if (!esPropio && (fila.original().isBlank() || fila.version().isBlank())) {
                errores.add(fila.archivo() + ": falta el archivo original o su versión");
            }
            if (!esPropio && !creditos.contains(fila.proyecto())) {
                errores.add(fila.archivo() + ": «" + fila.proyecto() + "» no aparece en CREDITOS.md");
            }
        }
        assertTrue(errores.isEmpty(), () -> String.join("\n", errores));
    }

    @Test
    void ningunArchivoApareceDosVeces() throws IOException {
        Map<String, Long> veces = filas().stream()
                .collect(Collectors.groupingBy(Fila::archivo, Collectors.counting()));
        veces.values().removeIf(cantidad -> cantidad == 1);
        assertTrue(veces.isEmpty(), () -> "Repetidos en procedencia.csv: " + veces.keySet());
    }

    /**
     * Las imágenes, sonidos y estructuras no pueden llevar una nota dentro, así que todas
     * se registran, también las propias. El código se registra si lleva «Origen:» o si
     * todavía menciona el paquete de otro mod.
     */
    @Test
    void todoLoAjenoEstaRegistrado() throws IOException {
        Set<String> registrados = filas().stream().map(Fila::archivo).collect(Collectors.toSet());
        List<String> faltan = new ArrayList<>();
        try (var archivos = Files.walk(RAIZ.resolve("src"))) {
            for (Path archivo : archivos.filter(Files::isRegularFile).toList()) {
                String ruta = RAIZ.relativize(archivo).toString().replace('\\', '/');
                if (necesitaRegistro(archivo) && !registrados.contains(ruta)) {
                    faltan.add(ruta);
                }
            }
        }
        assertTrue(faltan.isEmpty(), () -> "Faltan en procedencia.csv:\n" + String.join("\n", faltan));
    }

    private static boolean necesitaRegistro(Path archivo) throws IOException {
        String nombre = archivo.getFileName().toString();
        if (nombre.equals("ProcedenciaTest.java")) {
            return false;
        }
        if (!nombre.matches(".*\\.(java|json|toml|yml|yaml|txt|md|cfg|mcmeta|fsh|vsh|glsl)")) {
            return true;
        }
        String texto = Files.readString(archivo);
        return MARCA.matcher(texto).find() || PAQUETE_AJENO.matcher(texto).find();
    }

    private static List<Fila> filas() throws IOException {
        List<String> lineas = Files.readAllLines(RAIZ.resolve("procedencia.csv"));
        assertEquals(ENCABEZADO, lineas.getFirst(), "Encabezado de procedencia.csv");
        List<Fila> filas = new ArrayList<>();
        for (String linea : lineas.subList(1, lineas.size())) {
            if (linea.isBlank()) {
                continue;
            }
            String[] c = linea.split(";", -1);
            assertEquals(7, c.length, "Cada fila lleva 7 columnas: " + linea);
            filas.add(new Fila(c[0], c[1], c[2], c[3], c[4], c[5], c[6]));
        }
        return filas;
    }
}
