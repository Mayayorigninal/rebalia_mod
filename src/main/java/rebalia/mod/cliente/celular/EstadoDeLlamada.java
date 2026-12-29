package rebalia.mod.cliente.celular;

import com.mojang.blaze3d.platform.NativeImage;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import rebalia.mod.cliente.AjustesDelCliente;
import rebalia.mod.llamadas.Fase;
import rebalia.mod.llamadas.RedDeLlamadas;
import rebalia.mod.llamadas.Video;

/** Estado vivo de llamadas y videollamadas: timbre, aviso HUD, poses suavizadas y cuadros de video. */
public final class EstadoDeLlamada {
    private static final int TIMBRE_CADA = 45;

    static final class PoseSuave {
        float giro, inclina, golpe;
        float giroObj, inclinaObj, golpeObj;
        boolean agachado, saltando;

        void poner(RedDeLlamadas.Pose p) {
            giroObj = p.giro();
            inclinaObj = p.inclina();
            golpeObj = p.golpe();
            agachado = p.agachado();
            saltando = p.saltando();
        }

        void suavizar() {
            giro = Mth.lerp(0.35f, giro, giroObj);
            inclina = Mth.lerp(0.35f, inclina, inclinaObj);
            golpe = Mth.lerp(0.4f, golpe, golpeObj);
        }
    }

    private static RedDeLlamadas.Estado actual;
    private static final Map<UUID, PoseSuave> poses = new HashMap<>();
    private static final Map<UUID, EnvioDeFotos.Textura> cuadros = new HashMap<>();
    private static int ticksTimbre;
    private static long ultimoCuadroMs;
    private static boolean mandandoCuadro;

    private EstadoDeLlamada() {
    }

    static RedDeLlamadas.Estado actual() {
        return actual;
    }

    static PoseSuave pose(UUID quien) {
        return poses.get(quien);
    }

    static EnvioDeFotos.Textura cuadro(UUID quien) {
        return cuadros.get(quien);
    }

    static void olvidarTermino() {
        if (actual != null && actual.fase() == Fase.TERMINO.ordinal()) {
            actual = null;
        }
    }

    public static void recibir(CustomPacketPayload mensaje) {
        if (mensaje instanceof RedDeLlamadas.Estado nuevo) {
            Fase antes = actual == null ? null : faseDe(actual.fase());
            Fase ahora = faseDe(nuevo.fase());
            actual = nuevo;
            if (ahora == Fase.ENTRA) {
                if (antes != Fase.ENTRA) {
                    ticksTimbre = 0;
                    Tonos.sonarLlamada();
                }
                if (Minecraft.getInstance().screen instanceof VentanaDeCelular cel && !cel.muestra("llamadas")) {
                    App app = Aplicaciones.una("llamadas");
                    if (app != null) {
                        cel.abrir(app);
                    }
                }
            }
            if (ahora == Fase.TERMINO) {
                liberarCuadros();
                poses.clear();
            }
            if (Minecraft.getInstance().screen instanceof VentanaDeCelular cel) {
                cel.recibir(mensaje);
            }
        } else if (mensaje instanceof RedDeLlamadas.Pose p) {
            poses.computeIfAbsent(p.quien(), u -> new PoseSuave()).poner(p);
        } else if (mensaje instanceof RedDeLlamadas.CuadroDe c) {
            EnvioDeFotos.Textura tex = EnvioDeFotos.decodificar(c.jpeg(), 256, "rebalia_video");
            if (tex != null) {
                EnvioDeFotos.Textura vieja = cuadros.put(c.quien(), tex);
                if (vieja != null) {
                    vieja.cerrar();
                }
            }
        }
    }

    public static void tick() {
        poses.values().forEach(PoseSuave::suavizar);
        if (actual != null && actual.fase() == Fase.ENTRA.ordinal()) {
            if (++ticksTimbre % TIMBRE_CADA == 0) {
                Tonos.sonarLlamada();
            }
        }
    }

    /** Captura un cuadro JPEG si estamos en EN_LLAMADA con Video.REAL, respetando los límites del servidor. */
    public static void alTerminarCuadro() {
        if (mandandoCuadro || actual == null || actual.fase() != Fase.EN_LLAMADA.ordinal() || actual.personas().isEmpty()) {
            return;
        }
        RedDeLlamadas.Persona yo = actual.personas().getFirst();
        if (yo.video() != Video.REAL.ordinal()) {
            return;
        }
        int fps = Math.max(1, actual.limites().porSegundo());
        long ahora = Util.getMillis();
        if (ahora - ultimoCuadroMs < 1000L / fps) {
            return;
        }
        ultimoCuadroMs = ahora;
        int maxPeso = Math.min(actual.limites().peso(), RedDeLlamadas.PESO_DEL_CUADRO);
        mandandoCuadro = true;
        NativeImage toma = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget());
        Util.ioPool().execute(() -> {
            try {
                int w = toma.getWidth();
                int h = toma.getHeight();
                BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                for (int py = 0; py < h; py++) {
                    for (int px = 0; px < w; px++) {
                        int abgr = toma.getPixelRGBA(px, py);
                        img.setRGB(px, py, ((abgr & 0xFF) << 16) | (((abgr >> 8) & 0xFF) << 8) | ((abgr >> 16) & 0xFF));
                    }
                }
                boolean alta = AjustesDelCliente.CELULAR_VIDEO_ALTO.get();
                BufferedImage chica = recortarYEscalar(img, alta ? 240 : 128, alta ? 480 : 256);
                byte[] jpeg = EnvioDeFotos.aJpeg(chica, 0.6f);
                if (jpeg != null && jpeg.length > maxPeso) {
                    jpeg = EnvioDeFotos.comprimir(chica, alta ? 256 : 160, maxPeso);
                }
                if (jpeg != null && jpeg.length <= maxPeso) {
                    byte[] envio = jpeg;
                    Minecraft.getInstance().execute(() -> PacketDistributor.sendToServer(new RedDeLlamadas.Cuadro(envio)));
                }
            } finally {
                toma.close();
                mandandoCuadro = false;
            }
        });
    }

    /** Aviso compacto arriba a la derecha cuando entra una llamada con el celular cerrado. */
    public static void dibujarAviso(GuiGraphics dibujo, DeltaTracker tiempo) {
        if (actual == null || actual.fase() != Fase.ENTRA.ordinal()) {
            return;
        }
        if (Minecraft.getInstance().screen instanceof VentanaDeCelular) {
            return;
        }
        String quien = actual.personas().size() > 1 ? actual.personas().get(1).nombre()
                : actual.personas().isEmpty() ? "Alguien" : actual.personas().getFirst().nombre();
        String texto = "Llamada de " + quien;
        int w = Math.max(120, Trazos.letra().width(texto) + 20);
        int x = dibujo.guiWidth() - w - 8;
        int y = 8;
        Trazos.redondo(dibujo, x, y, x + w, y + 26, 6, 0xEE1C1C1E);
        dibujo.fill(x + 4, y + 5, x + 6, y + 21, Trazos.VERDE);
        dibujo.drawString(Trazos.letra(), texto, x + 11, y + 5, Trazos.BLANCO, false);
        dibujo.drawString(Trazos.letra(), "Abre tu celular", x + 11, y + 15, 0xFFA0A0A8, false);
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

    private static Fase faseDe(int cual) {
        Fase[] todas = Fase.values();
        return cual >= 0 && cual < todas.length ? todas[cual] : Fase.TERMINO;
    }

    private static void liberarCuadros() {
        cuadros.values().forEach(EnvioDeFotos.Textura::cerrar);
        cuadros.clear();
    }

    public static void limpiar() {
        actual = null;
        poses.clear();
        liberarCuadros();
        ticksTimbre = 0;
        mandandoCuadro = false;
    }
}
