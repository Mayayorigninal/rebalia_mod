package rebalia.mod.cliente.celular;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.slf4j.Logger;
import rebalia.mod.social.Album;

/** Fotos guardadas en la PC del jugador ({@code rebalia_mod/fotos/}) en JPEG ligero. */
final class FotosLocales {
    private static final Logger REGISTRO = LogUtils.getLogger();
    private static final int MAX_LADO = 960;
    private static final DateTimeFormatter NOMBRE = DateTimeFormatter.ofPattern("'foto_'yyyyMMdd_HHmmss_SSS'.jpg'");
    private static final DateTimeFormatter BONITA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private FotosLocales() {
    }

    static Path carpeta() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("rebalia_mod").resolve("fotos");
    }

    static boolean esVideo(Path archivo) {
        return archivo != null && archivo.getFileName().toString().toLowerCase().endsWith(".rvd");
    }

    static List<Path> listar() {
        Path dir = carpeta();
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> archivos = Files.list(dir)) {
            return archivos
                    .filter(Files::isRegularFile)
                    .filter(p -> {
                        String n = p.getFileName().toString().toLowerCase();
                        return n.endsWith(".jpg") || n.endsWith(".rvd");
                    })
                    .sorted(Comparator.comparing((Path p) -> p.getFileName().toString()).reversed())
                    .toList();
        } catch (IOException error) {
            REGISTRO.warn("No se pudo listar la galería de fotos", error);
            return List.of();
        }
    }

    /** Copia, escala y guarda en JPEG fuera del hilo del juego. Siempre cierra {@code captura}. */
    static void guardar(NativeImage captura, Runnable alTerminar) {
        guardar(captura, FiltrosCamara.Filtro.NINGUNO, alTerminar);
    }

    /** Copia, escala, estampa el filtro elegido y guarda en JPEG fuera del hilo del juego. */
    static void guardar(NativeImage captura, FiltrosCamara.Filtro filtro, Runnable alTerminar) {
        Util.ioPool().execute(() -> {
            try {
                Path dir = carpeta();
                Files.createDirectories(dir);
                int w = captura.getWidth();
                int h = captura.getHeight();
                BufferedImage original = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                for (int py = 0; py < h; py++) {
                    for (int px = 0; px < w; px++) {
                        int abgr = captura.getPixelRGBA(px, py);
                        int r = abgr & 0xFF;
                        int g = (abgr >> 8) & 0xFF;
                        int b = (abgr >> 16) & 0xFF;
                        original.setRGB(px, py, (r << 16) | (g << 8) | b);
                    }
                }
                BufferedImage finalImg = escalar(original, MAX_LADO);
                FiltrosCamara.estampar(finalImg, filtro);
                Path destino = dir.resolve(NOMBRE.format(LocalDateTime.now()));
                ImageIO.write(finalImg, "jpg", destino.toFile());
                if (alTerminar != null) {
                    Minecraft.getInstance().execute(alTerminar);
                }
            } catch (IOException error) {
                REGISTRO.warn("No se pudo guardar la foto", error);
            } finally {
                captura.close();
            }
        });
    }

    /** Carga todos los cuadros JPEG de un video local .rvd (lista vacía si falla). */
    static List<byte[]> leerCuadros(Path archivo) {
        if (!esVideo(archivo)) {
            return List.of();
        }
        try {
            return Album.separar(Files.readAllBytes(archivo));
        } catch (IOException error) {
            REGISTRO.warn("No se pudo leer el video {}", archivo, error);
            return List.of();
        }
    }

    /** Decodifica un cuadro JPEG escalado a {@code maxLado} en una textura nueva (el llamador debe cerrarla). */
    static DynamicTexture cargarCuadro(byte[] jpeg, int maxLado) {
        try {
            BufferedImage leida = ImageIO.read(new ByteArrayInputStream(jpeg));
            return leida == null ? null : aTextura(leida, maxLado);
        } catch (IOException error) {
            return null;
        }
    }

    /** Carga un JPEG (o el primer cuadro de un video .rvd) escalado a {@code maxLado}. */
    static DynamicTexture cargarTextura(Path archivo, int maxLado) {
        try {
            BufferedImage leida;
            if (esVideo(archivo)) {
                List<byte[]> cuadros = leerCuadros(archivo);
                if (cuadros.isEmpty()) {
                    return null;
                }
                leida = ImageIO.read(new ByteArrayInputStream(cuadros.getFirst()));
            } else {
                leida = ImageIO.read(archivo.toFile());
            }
            return leida == null ? null : aTextura(leida, maxLado);
        } catch (IOException error) {
            REGISTRO.warn("No se pudo leer la foto {}", archivo, error);
            return null;
        }
    }

    private static DynamicTexture aTextura(BufferedImage leida, int maxLado) {
        BufferedImage img = escalar(leida, maxLado);
        int w = img.getWidth();
        int h = img.getHeight();
        NativeImage nativa = new NativeImage(w, h, true);
        for (int py = 0; py < h; py++) {
            for (int px = 0; px < w; px++) {
                int rgb = img.getRGB(px, py);
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                nativa.setPixelRGBA(px, py, 0xFF000000 | (b << 16) | (g << 8) | r);
            }
        }
        DynamicTexture textura = new DynamicTexture(nativa);
        textura.upload();
        return textura;
    }

    static boolean borrar(Path archivo) {
        try {
            return Files.deleteIfExists(archivo);
        } catch (IOException error) {
            REGISTRO.warn("No se pudo borrar la foto {}", archivo, error);
            return false;
        }
    }

    static String fecha(Path archivo) {
        String nombre = archivo.getFileName().toString();
        if ((nombre.startsWith("foto_") && nombre.length() >= 20) || (nombre.startsWith("video_") && nombre.length() >= 21)) {
            int off = nombre.startsWith("video_") ? 6 : 5;
            String pref = nombre.startsWith("video_") ? "Video " : "";
            String y = nombre.substring(off, off + 4);
            String m = nombre.substring(off + 4, off + 6);
            String d = nombre.substring(off + 6, off + 8);
            String hh = nombre.substring(off + 9, off + 11);
            String mm = nombre.substring(off + 11, off + 13);
            return pref + d + "/" + m + "/" + y + " " + hh + ":" + mm;
        }
        try {
            return BONITA.format(LocalDateTime.ofInstant(
                    Files.getLastModifiedTime(archivo).toInstant(),
                    java.time.ZoneId.systemDefault()));
        } catch (IOException ignored) {
            return nombre;
        }
    }

    private static BufferedImage escalar(BufferedImage origen, int maxLado) {
        int w = origen.getWidth();
        int h = origen.getHeight();
        int mayor = Math.max(w, h);
        if (mayor <= maxLado) {
            return origen;
        }
        float factor = maxLado / (float) mayor;
        int nw = Math.max(1, Math.round(w * factor));
        int nh = Math.max(1, Math.round(h * factor));
        BufferedImage salida = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = salida.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(origen, 0, 0, nw, nh, null);
        g.dispose();
        return salida;
    }
}
