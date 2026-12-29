package rebalia.mod.cliente.celular;

import com.mojang.blaze3d.platform.NativeImage;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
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
    private static volatile boolean mandandoCuadro;
    private static boolean frontal = true;
    private static CameraType camaraAnterior;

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
        acomodarCamara();
        if (actual != null && actual.fase() == Fase.ENTRA.ordinal()) {
            if (++ticksTimbre % TIMBRE_CADA == 0) {
                Tonos.sonarLlamada();
            }
        }
    }

    private static boolean mandoVideo() {
        return actual != null && actual.fase() == Fase.EN_LLAMADA.ordinal() && !actual.personas().isEmpty()
                && actual.personas().getFirst().video() == Video.REAL.ordinal();
    }

    static boolean frontal() {
        return frontal;
    }

    static void ponerFrontal(boolean si) {
        frontal = si;
    }

    /** La frontal es la vista de frente del juego. Al dejar de mandar video vuelve la que tenía el jugador. */
    private static void acomodarCamara() {
        var opciones = Minecraft.getInstance().options;
        boolean toca = mandoVideo() && frontal && !VisorDeFoto.estaActivo();
        if (toca && camaraAnterior == null) {
            camaraAnterior = opciones.getCameraType();
            opciones.setCameraType(CameraType.THIRD_PERSON_FRONT);
        } else if (!toca && camaraAnterior != null) {
            if (!VisorDeFoto.estaActivo()) {
                opciones.setCameraType(camaraAnterior);
            }
            camaraAnterior = null;
        }
    }

    /** Con el mundo ya dibujado y antes que las ventanas: si no, se mandaría el propio celular. */
    public static void alDibujarElMundo() {
        long ahora = Util.getMillis();
        if (mandandoCuadro || !mandoVideo() || ahora - ultimoCuadroMs < 1000L / Math.max(1, actual.limites().porSegundo())) {
            return;
        }
        ultimoCuadroMs = ahora;
        int maxPeso = Math.min(actual.limites().peso(), RedDeLlamadas.PESO_DEL_CUADRO);
        boolean alta = AjustesDelCliente.CELULAR_VIDEO_ALTO.get();
        FiltrosCamara.Filtro filtro = camaraAnterior == null ? FiltrosCamara.Filtro.NINGUNO : FiltrosCamara.actual();
        NativeImage toma = CuadroEnVivo.tomar(alta ? 240 : 128, alta ? 480 : 256);
        mandandoCuadro = true;
        Util.ioPool().execute(() -> {
            try (toma) {
                BufferedImage imagen = CuadroEnVivo.aImagen(toma);
                FiltrosCamara.estampar(imagen, filtro);
                byte[] jpeg = EnvioDeFotos.comprimir(imagen, alta ? 480 : 256, maxPeso);
                if (jpeg != null && jpeg.length <= maxPeso) {
                    Minecraft.getInstance().execute(() -> {
                        if (mandoVideo()) {
                            PacketDistributor.sendToServer(new RedDeLlamadas.Cuadro(jpeg));
                        }
                    });
                }
            } finally {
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
        acomodarCamara();
        poses.clear();
        Retrato.olvidar();
        CuadroEnVivo.olvidar();
        liberarCuadros();
        ticksTimbre = 0;
        mandandoCuadro = false;
    }
}
