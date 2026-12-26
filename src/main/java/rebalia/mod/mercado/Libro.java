package rebalia.mod.mercado;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.slf4j.Logger;
import rebalia.mod.Ajustes;

/**
 * El registro de cada pago, en una hoja de cálculo por día dentro del mundo. Escribe en otro hilo, para que un disco
 * lento no trabe el juego. Solo sirve para mirar: el dinero de verdad está en el archivo de cada jugador.
 */
final class Libro {
    private static final Logger REGISTRO = LogUtils.getLogger();
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** Con esto Excel entiende los acentos. */
    private static final String MARCA = "\uFEFF";
    private static final String TITULOS = "hora,tipo,jugador,con,detalle,cambia,encima,cuenta,uuid\n";

    private final Path carpeta;
    private final ExecutorService escribano = Executors.newSingleThreadExecutor(tarea -> {
        var hilo = new Thread(tarea, "Registro de pagos de Rebalia");
        hilo.setDaemon(true);
        return hilo;
    });

    Libro(Path carpeta) {
        this.carpeta = carpeta;
        // Lo que esté antes de esta línea y después del último guardado pudo perderse, si el servidor se cayó.
        escribir(LocalDateTime.now(), "el servidor abrió", "", "", "", "", "", "", "");
        escribano.execute(this::tirarLosViejos);
    }

    void anotar(Caja.Movimiento movimiento, String jugador, UUID uuid, long encima, long saldo) {
        escribir(LocalDateTime.now(), movimiento.tipo(), jugador, movimiento.con(), movimiento.detalle(),
                Long.toString(movimiento.cambia()), Long.toString(encima), Long.toString(saldo), uuid.toString());
    }

    private void escribir(LocalDateTime ahora, String... celdas) {
        if (!Ajustes.REGISTRAR_PAGOS.get()) {
            return;
        }
        String renglon = HORA.format(ahora) + "," + String.join(",", Stream.of(celdas).map(Libro::celda).toList()) + "\n";
        Path archivo = carpeta.resolve(ahora.toLocalDate() + ".csv");
        escribano.execute(() -> {
            try {
                Files.createDirectories(carpeta);
                Files.writeString(archivo, Files.exists(archivo) ? renglon : MARCA + TITULOS + renglon, StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException error) {
                REGISTRO.error("No se pudo anotar un pago en {}: {}", archivo, renglon.strip(), error);
            }
        });
    }

    static String celda(String texto) {
        String limpio = texto.replaceAll("[\\r\\n]+", " ");
        // Una hoja de cálculo tomaría por fórmula un nombre que empiece así. Un número negativo sí es un número.
        if (limpio.matches("[=+@-].*") && !limpio.matches("-?\\d+")) {
            limpio = "'" + limpio;
        }
        return limpio.matches(".*[\",].*") ? '"' + limpio.replace("\"", "\"\"") + '"' : limpio;
    }

    private void tirarLosViejos() {
        LocalDate limite = LocalDate.now().minusDays(Ajustes.DIAS_DE_REGISTRO.get());
        if (!Files.isDirectory(carpeta)) {
            return;
        }
        try (Stream<Path> archivos = Files.list(carpeta)) {
            for (Path archivo : List.copyOf(archivos.toList())) {
                if (esDeAntes(archivo.getFileName().toString(), limite)) {
                    Files.delete(archivo);
                }
            }
        } catch (IOException error) {
            REGISTRO.warn("No se pudieron borrar los registros viejos de {}", carpeta, error);
        }
    }

    private static boolean esDeAntes(String nombre, LocalDate limite) {
        try {
            return nombre.endsWith(".csv") && LocalDate.parse(nombre.replace(".csv", "")).isBefore(limite);
        } catch (DateTimeParseException noEsUnRegistro) {
            return false;
        }
    }

    /** Espera a que se escriba lo pendiente. */
    void cerrar() {
        escribano.shutdown();
        try {
            if (!escribano.awaitTermination(10, TimeUnit.SECONDS)) {
                REGISTRO.warn("Quedaron pagos sin anotar en {}", carpeta);
            }
        } catch (InterruptedException interrumpido) {
            Thread.currentThread().interrupt();
        }
    }
}
