package rebalia.mod.muestra;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Lo que hace «/rebalia prueba»: un pueblo inventado con su gente, escrito en archivos como cualquier otro. */
public final class Muestra {
    private static final String NOMBRE = "prueba";
    public static final int MAXIMO = 400;
    public static final int RADIO = Pueblo.RADIO;

    private Muestra() {
    }

    /** Construye el pueblo alrededor de ese lugar y escribe los archivos de sus habitantes. */
    public static void crear(ServerLevel nivel, BlockPos centro, int habitantes, Path carpeta) throws IOException {
        Pueblo pueblo = new Pueblo(nivel, centro);
        pueblo.construir();
        borrarArchivos(carpeta);
        escribir(carpeta, "caminos/" + NOMBRE + ".yml", pueblo.mapa());
        for (Map.Entry<String, String> archivo : new Habitantes(pueblo.lugares).archivos(habitantes).entrySet()) {
            escribir(carpeta, archivo.getKey(), archivo.getValue());
        }
    }

    private static void escribir(Path carpeta, String archivo, String texto) throws IOException {
        Path ruta = carpeta.resolve(archivo);
        Files.createDirectories(ruta.getParent());
        Files.writeString(ruta, texto);
    }

    /** Quita a los habitantes de prueba. El pueblo se queda en el mundo. */
    public static void borrarArchivos(Path carpeta) throws IOException {
        for (String lugar : new String[] {"caminos", "agendas", "dias", "dialogos", "repertorios", "npcs/" + NOMBRE}) {
            Path dentro = carpeta.resolve(lugar);
            if (!Files.isDirectory(dentro)) {
                continue;
            }
            try (Stream<Path> archivos = Files.list(dentro)) {
                for (Path archivo : archivos.filter(a -> a.getFileName().toString().matches(NOMBRE + "(_.*)?\\.yml")).toList()) {
                    Files.delete(archivo);
                }
            }
        }
    }
}
