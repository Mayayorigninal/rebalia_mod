package rebalia.mod.apariencia;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** Las prendas, peinados, pieles y ojos que vienen dentro del mod. */
public final class Catalogo {
    private static final String CARPETA = "/assets/rebalia_mod/apariencia/";

    /** Un peinado completo hecho de varias capas. */
    public record Peinado(String genero, List<String> capas) {
    }

    private final Set<String> partes;
    private final List<Peinado> peinados;
    private final int[][] coloresPiel;

    private Catalogo() {
        partes = new LinkedHashSet<>(lineas("indice.txt"));
        peinados = lineas("peinados.txt").stream().map(linea -> {
            String[] palabras = linea.split(" ");
            return new Peinado(palabras[0], List.of(palabras).subList(1, palabras.length));
        }).toList();
        coloresPiel = paleta("colores_piel.txt");
    }

    private static final class Unico {
        static final Catalogo CATALOGO = new Catalogo();
    }

    public static Catalogo incluido() {
        return Unico.CATALOGO;
    }

    public boolean existe(String parte) {
        return partes.contains(parte);
    }

    public Set<String> partes() {
        return partes;
    }

    /** Las partes de una carpeta, como «ropa/mujer/panadero». */
    public List<String> en(String carpeta) {
        String prefijo = carpeta + "/";
        return partes.stream().filter(parte -> parte.startsWith(prefijo)
                && parte.indexOf('/', prefijo.length()) < 0).toList();
    }

    /** Los oficios que tienen ropa. */
    public Set<String> oficios() {
        Set<String> oficios = new TreeSet<>();
        for (String parte : partes) {
            String[] trozos = parte.split("/");
            if (trozos[0].equals("ropa")) {
                oficios.add(trozos[2]);
            }
        }
        return oficios;
    }

    public List<Peinado> peinados(boolean mujer) {
        String genero = genero(mujer);
        return peinados.stream().filter(p -> p.genero.equals(genero) || p.genero.equals("unisex")).toList();
    }

    public static String genero(boolean mujer) {
        return mujer ? "mujer" : "hombre";
    }

    /** @param oscuro y rojizo entre 0 y 1 */
    public int colorDePiel(double oscuro, double rojizo) {
        int[] fila = coloresPiel[(int) (Math.clamp(oscuro, 0, 1) * (coloresPiel.length - 1))];
        return fila[(int) (Math.clamp(rojizo, 0, 1) * (fila.length - 1))];
    }

    /** Qué tan oscuro y rojizo es el tono de la paleta más parecido a ese color. */
    public double[] tonoDePiel(int color) {
        double[] tono = {0, 0};
        int menor = Integer.MAX_VALUE;
        for (int i = 0; i < coloresPiel.length; i++) {
            for (int j = 0; j < coloresPiel[i].length; j++) {
                int lejos = 0;
                for (int bits = 0; bits <= 16; bits += 8) {
                    int canal = (coloresPiel[i][j] >> bits & 0xff) - (color >> bits & 0xff);
                    lejos += canal * canal;
                }
                if (lejos < menor) {
                    menor = lejos;
                    tono[0] = (double) i / (coloresPiel.length - 1);
                    tono[1] = (double) j / (coloresPiel[i].length - 1);
                }
            }
        }
        return tono;
    }

    private static int[][] paleta(String archivo) {
        return lineas(archivo).stream().map(linea -> List.of(linea.split(" ")).stream()
                .mapToInt(color -> Integer.parseInt(color, 16)).toArray()).toArray(int[][]::new);
    }

    private static List<String> lineas(String archivo) {
        try (InputStream entrada = Catalogo.class.getResourceAsStream(CARPETA + archivo)) {
            if (entrada == null) {
                throw new IllegalStateException("Falta dentro del mod: " + CARPETA + archivo);
            }
            return new String(entrada.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }
}
