package rebalia.mod.cliente.editor;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;
import rebalia.mod.apariencia.Dibujo;

/**
 * Trae un dibujo de esta computadora o de un enlace. Lo hace la computadora de quien lo pide, nunca el servidor, y en otro
 * hilo para que el juego no se detenga.
 */
final class Traer {
    /** @param dibujo null si no se pudo */
    record Traido(String nombre, byte[] png, Dibujo dibujo, String error) {
    }

    private interface Fuente {
        byte[] leer() throws IOException, InterruptedException;
    }

    private static final Duration ESPERA = Duration.ofSeconds(15);

    /** Para que dos clics no abran dos ventanas del sistema. */
    private static final AtomicBoolean ABIERTA = new AtomicBoolean();

    private Traer() {
    }

    /** Abre la ventana de archivos del sistema. Si se cierra sin elegir, no pasa nada. */
    static void elegir(Consumer<Path> alElegir) {
        if (!ABIERTA.compareAndSet(false, true)) {
            return;
        }
        Runnable ventana = () -> {
            try (MemoryStack pila = MemoryStack.stackPush()) {
                PointerBuffer tipos = pila.mallocPointer(1);
                tipos.put(pila.UTF8("*.png")).flip();
                String elegido = TinyFileDialogs.tinyfd_openFileDialog("Elige un dibujo de 64x64", "", tipos, "Imagen PNG", false);
                if (elegido != null) {
                    Minecraft.getInstance().execute(() -> alElegir.accept(Path.of(elegido)));
                }
            } finally {
                ABIERTA.set(false);
            }
        };
        if (Util.getPlatform() == Util.OS.OSX) {
            // macOS solo la abre desde el hilo principal.
            ventana.run();
        } else {
            var hilo = new Thread(ventana, "Elegir un dibujo");
            hilo.setDaemon(true);
            hilo.start();
        }
    }

    static void deArchivo(Path ruta, Consumer<Traido> alLlegar) {
        String archivo = ruta.getFileName().toString();
        traer(archivo.replaceFirst("\\.[^.]*$", ""), alLlegar, () -> {
            try (InputStream entrada = Files.newInputStream(ruta)) {
                return entrada.readNBytes(Dibujo.PESO_MAXIMO + 1);
            }
        });
    }

    static void deEnlace(String enlace, Consumer<Traido> alLlegar) {
        URI lugar;
        try {
            lugar = URI.create(enlace.strip());
        } catch (IllegalArgumentException malEscrito) {
            lugar = URI.create("");
        }
        if (!"https".equals(lugar.getScheme()) || lugar.getHost() == null) {
            alLlegar.accept(new Traido("", null, null, "el enlace debe empezar con https://"));
            return;
        }
        String ultimo = lugar.getPath() == null ? "" : lugar.getPath().replaceFirst(".*/", "").replaceFirst("\\.[^.]*$", "");
        var pedido = HttpRequest.newBuilder(lugar).timeout(ESPERA).build();
        traer(ultimo, alLlegar, () -> {
            try (HttpClient cliente = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(ESPERA).build()) {
                HttpResponse<InputStream> respuesta = cliente.send(pedido, HttpResponse.BodyHandlers.ofInputStream());
                try (InputStream entrada = respuesta.body()) {
                    if (respuesta.statusCode() != 200) {
                        throw new IOException("esa página contestó con el error " + respuesta.statusCode());
                    }
                    return entrada.readNBytes(Dibujo.PESO_MAXIMO + 1);
                } finally {
                    // Si pesaba de más, no hay que esperar a que acabe de llegar.
                    cliente.shutdownNow();
                }
            }
        });
    }

    private static void traer(String nombre, Consumer<Traido> alLlegar, Fuente fuente) {
        CompletableFuture.supplyAsync(() -> {
            try {
                byte[] png = fuente.leer();
                return new Traido(nombre, Dibujo.limpiar(png), Dibujo.leer(png), "");
            } catch (IllegalArgumentException noSirve) {
                return new Traido(nombre, null, null, noSirve.getMessage());
            } catch (IOException noSePudo) {
                return new Traido(nombre, null, null, "no se pudo traer: " + noSePudo.getMessage());
            } catch (InterruptedException parado) {
                Thread.currentThread().interrupt();
                return new Traido(nombre, null, null, "se interrumpió");
            }
        }, Util.ioPool()).thenAcceptAsync(alLlegar, Minecraft.getInstance());
    }
}
