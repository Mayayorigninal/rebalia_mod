package rebalia.mod.cliente;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;
import rebalia.mod.RebaliaMod;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.apariencia.Compositor;
import rebalia.mod.apariencia.Dibujo;
import rebalia.mod.apariencia.Prenda;
import rebalia.mod.entidad.RedDePrendas;

/** El dibujo de cada parte de un NPC: las que trae el mod se leen de él, y las de Rebalia se le piden al servidor. */
public final class Partes {
    private static final Logger REGISTRO = LogUtils.getLogger();
    private static final int[] NADA = new int[Compositor.LADO * Compositor.LADO];
    /** Cada cuánto se vuelve a pedir una que no llega, en milisegundos. */
    private static final long INSISTIR = 5000;
    /** Con esto empieza una que solo existe en esta computadora, mientras alguien decide si la sube. */
    private static final String DE_AQUI = Prenda.PROPIA + "-";

    private static final Map<String, int[]> DEL_MOD = new ConcurrentHashMap<>();
    private static final Map<String, int[]> PROPIAS = new ConcurrentHashMap<>();
    private static final Map<String, Long> PEDIDAS = new ConcurrentHashMap<>();
    private static int cuantasDeAqui;

    private Partes() {
    }

    /** Los píxeles de una parte. Null si está vacía, que es que no lleva. */
    public static int[] dibujo(String parte) {
        if (parte.isEmpty()) {
            return null;
        }
        return Prenda.esPropia(parte) ? PROPIAS.getOrDefault(parte, NADA) : DEL_MOD.computeIfAbsent(parte, Partes::leer);
    }

    /** Si ya se puede dibujar. Lo que falte se pide. */
    public static boolean estan(Apariencia apariencia) {
        boolean todas = true;
        for (String parte : (Iterable<String>) Stream.concat(Stream.of(apariencia.piel(), apariencia.ropa()), apariencia.pelo().stream())::iterator) {
            if (Prenda.esPropia(parte) && !PROPIAS.containsKey(parte)) {
                todas = false;
                pedir(parte);
            }
        }
        return todas;
    }

    private static void pedir(String parte) {
        long ahora = Util.getMillis();
        Long antes = PEDIDAS.get(parte);
        if (antes == null || ahora - antes > INSISTIR) {
            PEDIDAS.put(parte, ahora);
            PacketDistributor.sendToServer(new RedDePrendas.Pedir(parte));
        }
    }

    static void recibir(RedDePrendas.Llega mensaje) {
        int[] pixeles = NADA;
        if (mensaje.png().length > 0) {
            try {
                pixeles = Dibujo.leer(mensaje.png()).pixeles();
            } catch (IllegalArgumentException noSirve) {
                REGISTRO.warn("No sirve el dibujo de {}: {}", mensaje.parte(), noSirve.getMessage());
            }
        }
        PROPIAS.put(mensaje.parte(), pixeles);
        PEDIDAS.remove(mensaje.parte());
    }

    /** Para probarse un dibujo que todavía no está en el servidor. Devuelve el nombre de su parte. */
    public static String deAqui(Dibujo dibujo) {
        PROPIAS.keySet().removeIf(parte -> parte.startsWith(DE_AQUI));
        String parte = DE_AQUI + "/" + cuantasDeAqui++;
        PROPIAS.put(parte, dibujo.pixeles());
        return parte;
    }

    /** Un NPC como la skin de un jugador, para guardarla. Null si aún faltan dibujos. */
    public static int[] comoSkin(Apariencia apariencia) {
        return estan(apariencia) ? Compositor.componer(apariencia, false, Partes::dibujo) : null;
    }

    /** Al cambiar de paquete de recursos. */
    static void olvidarLasDelMod() {
        DEL_MOD.clear();
    }

    /** Al salir de un servidor: el siguiente tiene las suyas. */
    static void olvidarLasDelServidor() {
        PROPIAS.clear();
        PEDIDAS.clear();
    }

    /** Del mod, o de un paquete de recursos que la cambie. */
    private static int[] leer(String parte) {
        ResourceLocation lugar = ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, "textures/apariencia/" + parte + ".png");
        int[] pixeles = new int[Compositor.LADO * Compositor.LADO];
        try (InputStream archivo = Minecraft.getInstance().getResourceManager().open(lugar);
                NativeImage imagen = NativeImage.read(archivo)) {
            for (int i = 0; i < pixeles.length; i++) {
                int color = imagen.getPixelRGBA(i % Compositor.LADO, i / Compositor.LADO);
                pixeles[i] = color & 0xFF00FF00 | (color & 0xFF) << 16 | color >> 16 & 0xFF;
            }
        } catch (IOException | IllegalArgumentException error) {
            REGISTRO.warn("No se pudo leer la textura {}: {}", lugar, error.getMessage());
        }
        return pixeles;
    }
}
