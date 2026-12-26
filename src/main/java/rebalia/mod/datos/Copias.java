package rebalia.mod.datos;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Lo que decía cada archivo antes de cada cambio hecho con el editor. Está en copias/, y se puede borrar sin problema. */
public final class Copias {
    private static final String CARPETA = "copias";
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss-SSS");
    private static final Pattern NOMBRE = Pattern.compile("(\\d{4}-\\d\\d-\\d\\d)_(\\d\\d)-(\\d\\d)-\\d\\d-\\d{3}(?:_\\d+)?_(.*)\\.yml");

    /**
     * @param nombre el de su archivo
     * @param cuando día y hora en que dejó de usarse, según el reloj del servidor
     * @param quien  quién hizo el cambio que la reemplazó
     */
    public record Copia(String nombre, String cuando, String quien) {
    }

    private final Path raiz;
    private final int maximo;

    Copias(Path raiz, int maximo) {
        this.raiz = raiz;
        this.maximo = maximo;
    }

    private Path carpeta(String archivo) {
        return raiz.resolve(CARPETA).resolve(archivo.substring(0, archivo.lastIndexOf('.')));
    }

    void guardar(String archivo, String texto, String quien) throws IOException {
        Path carpeta = carpeta(archivo);
        Files.createDirectories(carpeta);
        String fecha = LocalDateTime.now().format(FECHA);
        String firma = "_" + quien.replaceAll("[^\\w-]", "") + ".yml";
        Path ruta = carpeta.resolve(fecha + firma);
        for (int i = 2; Files.exists(ruta); i++) {
            ruta = carpeta.resolve(fecha + "_" + i + firma);
        }
        Files.writeString(ruta, texto);
        List<Copia> todas = de(archivo);
        for (Copia vieja : todas.subList(Math.min(maximo, todas.size()), todas.size())) {
            Files.deleteIfExists(carpeta.resolve(vieja.nombre()));
        }
    }

    /** Guarda aparte el dibujo de una prenda que se borró, por si hace falta. */
    void apartar(Path dibujo, String archivo) throws IOException {
        Path carpeta = carpeta(archivo);
        Files.createDirectories(carpeta);
        Files.move(dibujo, carpeta.resolve(LocalDateTime.now().format(FECHA) + ".png"), StandardCopyOption.REPLACE_EXISTING);
    }

    /** Las de ese archivo, primero la más nueva. */
    public List<Copia> de(String archivo) throws IOException {
        Path carpeta = carpeta(archivo);
        if (!Files.isDirectory(carpeta)) {
            return List.of();
        }
        List<String> nombres;
        try (Stream<Path> rutas = Files.list(carpeta)) {
            nombres = new ArrayList<>(rutas.map(ruta -> ruta.getFileName().toString()).toList());
        }
        nombres.sort(Collections.reverseOrder());
        List<Copia> copias = new ArrayList<>();
        for (String nombre : nombres) {
            Matcher partes = NOMBRE.matcher(nombre);
            if (partes.matches()) {
                copias.add(new Copia(nombre, partes.group(1) + " " + partes.group(2) + ":" + partes.group(3), partes.group(4)));
            }
        }
        return copias;
    }

    /** Lo que decía esa copia, o null si ya no existe. */
    public String leer(String archivo, String nombre) throws IOException {
        if (de(archivo).stream().noneMatch(copia -> copia.nombre().equals(nombre))) {
            return null;
        }
        return Files.readString(carpeta(archivo).resolve(nombre));
    }
}
