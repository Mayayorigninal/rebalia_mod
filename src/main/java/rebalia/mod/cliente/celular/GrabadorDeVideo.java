package rebalia.mod.cliente.celular;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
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
    private static volatile boolean guardando;
    private static volatile boolean comprimiendo;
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

    /** Con el mundo ya dibujado y antes de los letreros del visor, para que no salgan en el video. */
    static void alDibujarElMundo() {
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
        // Si la computadora no alcanza a tomar diez por segundo, el anterior se repite: así el video no sale acelerado.
        int lugar = (int) ((ahora - inicioMs) * FPS / 1000L);
        NativeImage toma = CuadroEnVivo.tomar(ANCHO, ALTO);
        Util.ioPool().execute(() -> {
            try (toma) {
                BufferedImage cuadro = CuadroEnVivo.aImagen(toma);
                FiltrosCamara.estampar(cuadro, filtro);
                byte[] jpeg = EnvioDeFotos.comprimir(cuadro, ALTO, RedDeFotos.PESO_EN_VIDEO);
                if (jpeg != null) {
                    synchronized (cuadros) {
                        while (!cuadros.isEmpty() && cuadros.size() < Math.min(lugar, MAX_CUADROS - 1)) {
                            cuadros.add(cuadros.getLast());
                        }
                        cuadros.add(jpeg);
                    }
                }
            } finally {
                comprimiendo = false;
            }
        });
    }

    private static int sizeCuadros() {
        synchronized (cuadros) {
            return cuadros.size();
        }
    }
}
