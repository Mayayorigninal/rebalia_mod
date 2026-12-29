package rebalia.mod.datos;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.locks.LockSupport;
import java.util.regex.Pattern;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.apariencia.Dibujo;

/**
 * Cambia los archivos de la carpeta del servidor cuando alguien usa el editor. Antes de escribir revisa la carpeta
 * entera con el cambio puesto: si algo se rompe, no guarda nada y dice qué. De lo que había queda una copia.
 */
public final class Guardador {
    /** Solo dentro de esas carpetas y sin puntos en el nombre, para que nadie escriba en otro lado del servidor. */
    private static final Pattern PERMITIDO =
            Pattern.compile("(npcs|agendas|dias|dialogos|repertorios|tiendas|cartas|caminos|casas|bloques|prendas|apariencias|correcciones|notas)(/[\\p{L}\\d_-]+)+\\.ya?ml");
    /** Con todos se espera poco más de un segundo. */
    private static final int INTENTOS = 10;
    public static final int LARGO_MAXIMO = 200_000;

    public enum Fin {
        GUARDADO,
        /** Algo está mal escrito, o dejaría mal a otro archivo. */
        RECHAZADO,
        /** Alguien más lo cambió mientras tanto. */
        CAMBIO_MIENTRAS
    }

    /**
     * @param lectura   lo que hay que empezar a usar, o null si no se guardó
     * @param problemas lo que está mal en ese archivo y lo que el cambio descompondría en otros
     */
    public record Resultado(Fin fin, Datos.Lectura lectura, List<Problema> problemas) {
    }

    private final Path raiz;
    private final Catalogo catalogo;
    private final Copias copias;

    public Guardador(Path raiz, Catalogo catalogo, int copiasPorArchivo) {
        this.raiz = raiz;
        this.catalogo = catalogo;
        this.copias = new Copias(raiz, copiasPorArchivo);
    }

    public static boolean sePuedeEditar(String archivo) {
        return archivo.length() < 200 && PERMITIDO.matcher(archivo).matches();
    }

    /** Identifica lo que dice un archivo, para notar si cambió. "" es que no existe. */
    public static String huella(String texto) {
        return texto == null ? "" : UUID.nameUUIDFromBytes(texto.getBytes(StandardCharsets.UTF_8)).toString();
    }

    /** Lo que dice ese archivo, o null si no existe. */
    public String leer(String archivo) throws IOException {
        exigirPermitido(archivo);
        Path ruta = raiz.resolve(archivo);
        return Files.isRegularFile(ruta) ? Files.readString(ruta) : null;
    }

    public Copias copias() {
        return copias;
    }

    private static void exigirPermitido(String archivo) {
        if (!sePuedeEditar(archivo)) {
            throw new IllegalArgumentException("«" + archivo + "» no es un archivo de los NPCs");
        }
    }

    /**
     * @param huella la de lo que decía cuando se abrió
     * @param texto  lo que dirá, o null para borrarlo
     * @param quien  el nombre de quien lo cambia, que queda en la copia
     */
    public Resultado guardar(String archivo, String huella, String texto, String quien, Datos enUso) throws IOException {
        String actual = leer(archivo);
        if (!huella(actual).equals(huella)) {
            return new Resultado(Fin.CAMBIO_MIENTRAS, null, List.of());
        }
        if (texto != null && texto.length() > LARGO_MAXIMO) {
            return new Resultado(Fin.RECHAZADO, null, List.of(new Problema(archivo, 0, "es demasiado largo")));
        }
        Resultado resultado = revisar(Collections.singletonMap(archivo, texto), enUso);
        if (resultado.fin() == Fin.GUARDADO) {
            escribir(archivo, actual, texto, quien);
        }
        return resultado;
    }

    /** Cambia varios archivos de una vez: o quedan todos, o ninguno. Con null se borran. */
    public Resultado guardarJuntos(Map<String, String> textos, String quien, Datos enUso) throws IOException {
        textos.keySet().forEach(Guardador::exigirPermitido);
        Resultado resultado = revisar(textos, enUso);
        if (resultado.fin() == Fin.GUARDADO) {
            for (Map.Entry<String, String> uno : textos.entrySet()) {
                escribir(uno.getKey(), leer(uno.getKey()), uno.getValue(), quien);
            }
        }
        return resultado;
    }

    /** Escribe sin revisar la carpeta entera: es para lo que arma el juego y no cambia nada de los demás archivos. */
    public void anotar(String archivo, String texto, String quien) throws IOException {
        escribir(archivo, leer(archivo), texto, quien);
    }

    /** Lee la carpeta como si ya se hubiera guardado. Se rechaza si ese archivo quedaría mal o si descompondría otro. */
    private Resultado revisar(Map<String, String> textos, Datos enUso) {
        Set<Problema> deAntes = new HashSet<>(Carpeta.leer(raiz, catalogo, enUso).problemas());
        Datos.Lectura nueva = Carpeta.leer(raiz, catalogo, enUso, textos);
        List<Problema> suyos = nueva.problemas().stream()
                .filter(uno -> textos.containsKey(uno.archivo()) || uno.grave() && !deAntes.contains(uno)).toList();
        boolean mal = suyos.stream().anyMatch(Problema::grave);
        return new Resultado(mal ? Fin.RECHAZADO : Fin.GUARDADO, mal ? null : nueva, suyos);
    }

    private void escribir(String archivo, String actual, String texto, String quien) throws IOException {
        if (actual != null) {
            copias.guardar(archivo, actual, quien);
        }
        escribir(raiz.resolve(archivo), texto);
        Path dibujo = raiz.resolve(Ropero.dibujoDe(archivo));
        if (texto == null && archivo.startsWith(Ropero.CARPETA + "/") && Files.exists(dibujo)) {
            copias.apartar(dibujo, archivo);
        }
    }

    // ---- Prendas ----

    /**
     * Guarda una prenda nueva: primero su dibujo y luego lo que la describe.
     *
     * @param png lo que mandó el jugador. Se abre y se vuelve a escribir, así en el servidor solo quedan los colores
     * @throws IllegalArgumentException si la imagen no sirve
     */
    public Resultado subir(String archivo, byte[] png, String texto, String quien, Datos enUso) throws IOException {
        exigirPermitido(archivo);
        byte[] limpio = Dibujo.limpiar(png);
        Path dibujo = raiz.resolve(Ropero.dibujoDe(archivo));
        if (Files.exists(dibujo) || leer(archivo) != null) {
            return new Resultado(Fin.CAMBIO_MIENTRAS, null, List.of());
        }
        Files.createDirectories(dibujo.getParent());
        Files.write(dibujo, limpio);
        Resultado resultado = guardar(archivo, "", texto, quien, enUso);
        if (resultado.fin() != Fin.GUARDADO) {
            Files.deleteIfExists(dibujo);
        }
        return resultado;
    }

    /** Primero escribe aparte y luego cambia uno por otro: si se va la luz, queda el viejo o el nuevo, nunca medio. */
    private static void escribir(Path ruta, String texto) throws IOException {
        if (texto == null) {
            Files.deleteIfExists(ruta);
            return;
        }
        Files.createDirectories(ruta.getParent());
        Path aparte = ruta.resolveSibling(ruta.getFileName() + ".nuevo");
        Files.writeString(aparte, texto);
        for (int intento = 1; ; intento++) {
            try {
                cambiar(aparte, ruta);
                return;
            } catch (AccessDeniedException ocupado) {
                // En Windows no se puede cambiar un archivo mientras otro programa lo lee, como un antivirus. Casi siempre es un instante.
                if (intento == INTENTOS) {
                    throw new IOException("otro programa tiene abierto «" + ruta.getFileName() + "». Ciérralo e inténtalo otra vez", ocupado);
                }
                LockSupport.parkNanos(intento * 20_000_000L);
            }
        }
    }

    private static void cambiar(Path aparte, Path ruta) throws IOException {
        try {
            Files.move(aparte, ruta, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException noSePuede) {
            Files.move(aparte, ruta, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
