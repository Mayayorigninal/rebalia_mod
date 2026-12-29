package rebalia.mod.cliente.celular;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import org.slf4j.Logger;
import rebalia.mod.social.Album;
import rebalia.mod.social.RedDeFotos;

/** Grabador de video corto (máximo 15 s, sin audio, 240x480 a 10 fps) comprimido en hilo de fondo. */
final class GrabadorDeVideo {
    static final int ANCHO = 240;
    static final int ALTO = 480;
    static final int FPS = 10;
    static final int MAX_SEGUNDOS = 15;
    static final int MAX_CUADROS = FPS * MAX_SEGUNDOS;

    private static final Logger REGISTRO = LogUtils.getLogger();
    private static final DateTimeFormatter NOMBRE = DateTimeFormatter.ofPattern("'video_'yyyyMMdd_HHmmss_SSS'.rvd'");

    private static boolean grabando;
    private static boolean guardando;
    private static boolean comprimiendo;
    private static long inicioMs;
    private static long ultimoCuadroMs;
    private static final List<byte[]> cuadros = new ArrayList<>();
    private static FiltrosCamara.Filtro filtroFijo = FiltrosCamara.Filtro.NINGUNO;
    private static Runnable alGuardar;

    private GrabadorDeVideo() {
    }

    static boolean grabando() {
        return grabando;
    }

    static boolean ocupado() {
        return guardando;
    }

    static int segundos() {
        if (!grabando) {
            return 0;
        }
        return (int) Math.min(MAX_SEGUNDOS, (Util.getMillis() - inicioMs) / 1000L);
    }

    static void empezar(FiltrosCamara.Filtro filtro, Runnable alTerminar) {
        if (grabando || guardando) {
            return;
        }
        grabando = true;
        comprimiendo = false;
        inicioMs = Util.getMillis();
        ultimoCuadroMs = 0;
        filtroFijo = filtro == null ? FiltrosCamara.Filtro.NINGUNO : filtro;
        alGuardar = alTerminar;
        synchronized (cuadros) {
            cuadros.clear();
        }
    }

    static void detener(boolean guardar) {
        if (!grabando) {
            return;
        }
        grabando = false;
        if (!guardar) {
            synchronized (cuadros) {
                cuadros.clear();
            }
            return;
        }
        List<byte[]> copia;
        synchronized (cuadros) {
            if (cuadros.isEmpty()) {
                return;
            }
            copia = new ArrayList<>(cuadros);
            cuadros.clear();
        }
        guardando = true;
        Runnable cb = alGuardar;
        alGuardar = null;
        Util.ioPool().execute(() -> {
            try {
                Path dir = FotosLocales.carpeta();
                Files.createDirectories(dir);
                byte[] junto = Album.juntar(copia);
                Path destino = dir.resolve(NOMBRE.format(LocalDateTime.now()));
                Files.write(destino, junto);
                if (cb != null) {
                    Minecraft.getInstance().execute(cb);
                }
            } catch (IOException error) {
                REGISTRO.warn("No se pudo guardar el video", error);
            } finally {
                guardando = false;
            }
        });
    }

    /** Captura un cuadro si corresponde por tiempo (10 fps) y corta automáticamente al llegar a 15 s. */
    static void alTerminarCuadro() {
        if (!grabando) {
            return;
        }
        long ahora = Util.getMillis();
        if (ahora - inicioMs >= MAX_SEGUNDOS * 1000L || sizeCuadros() >= MAX_CUADROS) {
            detener(true);
            return;
        }
        if (comprimiendo || ahora - ultimoCuadroMs < 1000L / FPS) {
            return;
        }
        ultimoCuadroMs = ahora;
        comprimiendo = true;
        FiltrosCamara.Filtro filtro = filtroFijo;
        NativeImage toma = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget());
        Util.ioPool().execute(() -> {
            try {
                BufferedImage img = new BufferedImage(toma.getWidth(), toma.getHeight(), BufferedImage.TYPE_INT_RGB);
                for (int py = 0; py < toma.getHeight(); py++) {
                    for (int px = 0; px < toma.getWidth(); px++) {
                        int abgr = toma.getPixelRGBA(px, py);
                        img.setRGB(px, py, ((abgr & 0xFF) << 16) | (((abgr >> 8) & 0xFF) << 8) | ((abgr >> 16) & 0xFF));
                    }
                }
                BufferedImage cuadro = recortarYEscalar(img, ANCHO, ALTO);
                FiltrosCamara.estampar(cuadro, filtro);
                byte[] jpeg = EnvioDeFotos.comprimir(cuadro, ALTO, RedDeFotos.PESO_EN_VIDEO);
                if (jpeg != null) {
                    synchronized (cuadros) {
                        if (cuadros.size() < MAX_CUADROS) {
                            cuadros.add(jpeg);
                        }
                    }
                }
            } finally {
                toma.close();
                comprimiendo = false;
            }
        });
    }

    private static BufferedImage recortarYEscalar(BufferedImage origen, int destinoAncho, int destinoAlto) {
        double proporcion = destinoAncho / (double) destinoAlto;
        int sw = origen.getWidth();
        int sh = origen.getHeight();
        int cw = sw;
        int ch = sh;
        if (sw / (double) sh > proporcion) {
            cw = Math.max(1, (int) Math.round(sh * proporcion));
        } else {
            ch = Math.max(1, (int) Math.round(sw / proporcion));
        }
        int sx = (sw - cw) / 2;
        int sy = (sh - ch) / 2;
        BufferedImage salida = new BufferedImage(destinoAncho, destinoAlto, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = salida.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(origen, 0, 0, destinoAncho, destinoAlto, sx, sy, sx + cw, sy + ch, null);
        g.dispose();
        return salida;
    }

    private static int sizeCuadros() {
        synchronized (cuadros) {
            return cuadros.size();
        }
    }
}
