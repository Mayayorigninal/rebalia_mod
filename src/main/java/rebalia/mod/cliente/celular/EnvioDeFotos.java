package rebalia.mod.cliente.celular;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;
import rebalia.mod.celular.RedDelCelular;
import rebalia.mod.social.Album;
import rebalia.mod.social.RedDeFotos;

/** Subida y descarga compartida de fotos/videos entre la red social y los mensajes. */
public final class EnvioDeFotos {
    private static final Logger REGISTRO = LogUtils.getLogger();
    private static final int MAX_MINIS = 16;

    record Textura(ResourceLocation id, DynamicTexture din, int ancho, int alto) {
        void cerrar() {
            Minecraft.getInstance().getTextureManager().release(id);
            din.close();
        }
    }

    private record Clave(int album, boolean miniatura) {
    }

    private static final class Armado {
        final byte[] datos;
        int recibidos;

        Armado(int total) {
            datos = new byte[total];
        }
    }

    private static int siguienteEnvio = 1;
    private static final Set<Clave> pedidas = new HashSet<>();
    private static final Map<Clave, Armado> bajando = new HashMap<>();
    private static final Map<Integer, List<byte[]>> completos = new LinkedHashMap<>(8, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Integer, List<byte[]>> eldest) {
            if (size() > 6) {
                pedidas.remove(new Clave(eldest.getKey(), false));
                return true;
            }
            return false;
        }
    };
    private static final Map<Integer, Textura> miniaturas = new LinkedHashMap<>(20, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Integer, Textura> eldest) {
            if (size() > MAX_MINIS) {
                eldest.getValue().cerrar();
                pedidas.remove(new Clave(eldest.getKey(), true));
                return true;
            }
            return false;
        }
    };

    private EnvioDeFotos() {
    }

    static int subirTexto(UUID para, String texto) {
        int envio = siguienteEnvio++;
        PacketDistributor.sendToServer(new RedDeFotos.Empezar(envio, para, texto, List.of(), 0));
        return envio;
    }

    static int subirFoto(UUID para, String texto, Path archivo) {
        if (FotosLocales.esVideo(archivo)) {
            return subirVideo(para, texto, archivo);
        }
        int envio = siguienteEnvio++;
        Util.ioPool().execute(() -> {
            try {
                BufferedImage leida = ImageIO.read(archivo.toFile());
                if (leida == null) {
                    avisar("No se pudo leer la foto.", true);
                    return;
                }
                byte[] mini = comprimir(leida, 200, RedDeFotos.PESO_DE_LA_MINIATURA);
                byte[] cuadro = comprimir(leida, 540, RedDeFotos.PESO_DE_UN_CUADRO);
                if (mini == null || cuadro == null || mini.length > RedDeFotos.PESO_DE_LA_MINIATURA
                        || cuadro.length > RedDeFotos.PESO_DE_UN_CUADRO) {
                    avisar("La foto es demasiado pesada para enviarla.", true);
                    return;
                }
                Minecraft.getInstance().execute(() -> {
                    PacketDistributor.sendToServer(new RedDeFotos.Empezar(envio, para, texto, List.of(mini.length, cuadro.length), 0));
                    enviarBytes(envio, mini);
                    enviarBytes(envio, cuadro);
                });
            } catch (IOException error) {
                REGISTRO.warn("No se pudo preparar la foto para subir", error);
                avisar("No se pudo preparar la foto.", true);
            }
        });
        return envio;
    }

    static int subirVideo(UUID para, String texto, Path archivo) {
        int envio = siguienteEnvio++;
        Util.ioPool().execute(() -> {
            try {
                List<byte[]> cuadros = FotosLocales.leerCuadros(archivo);
                if (cuadros.isEmpty()) {
                    avisar("No se pudo leer el video.", true);
                    return;
                }
                if (cuadros.size() >= 1000) {
                    avisar("El video tiene demasiados cuadros.", true);
                    return;
                }
                BufferedImage portada = ImageIO.read(new ByteArrayInputStream(cuadros.getFirst()));
                if (portada == null) {
                    avisar("No se pudo leer la portada del video.", true);
                    return;
                }
                byte[] mini = comprimir(portada, 200, RedDeFotos.PESO_DE_LA_MINIATURA);
                if (mini == null || mini.length > RedDeFotos.PESO_DE_LA_MINIATURA) {
                    avisar("La miniatura del video excede el límite.", true);
                    return;
                }
                List<byte[]> listos = new ArrayList<>(cuadros.size());
                List<Integer> pesos = new ArrayList<>(cuadros.size() + 1);
                pesos.add(mini.length);
                for (byte[] crudo : cuadros) {
                    byte[] c = crudo;
                    if (c.length > RedDeFotos.PESO_EN_VIDEO) {
                        BufferedImage img = ImageIO.read(new ByteArrayInputStream(crudo));
                        c = img == null ? null : comprimir(img, 360, RedDeFotos.PESO_EN_VIDEO);
                    }
                    if (c == null || c.length > RedDeFotos.PESO_EN_VIDEO) {
                        avisar("Un cuadro del video excede el peso máximo.", true);
                        return;
                    }
                    listos.add(c);
                    pesos.add(c.length);
                }
                Minecraft.getInstance().execute(() -> {
                    PacketDistributor.sendToServer(new RedDeFotos.Empezar(envio, para, texto, pesos, GrabadorDeVideo.FPS));
                    enviarBytes(envio, mini);
                    for (byte[] c : listos) {
                        enviarBytes(envio, c);
                    }
                });
            } catch (IOException error) {
                REGISTRO.warn("No se pudo preparar el video para subir", error);
                avisar("No se pudo preparar el video.", true);
            }
        });
        return envio;
    }

    private static void avisar(String texto, boolean error) {
        Minecraft juego = Minecraft.getInstance();
        juego.execute(() -> {
            if (juego.screen instanceof VentanaDeCelular cel) {
                cel.recibir(new RedDelCelular.Noticia(texto, error));
            } else if (juego.player != null) {
                juego.player.displayClientMessage(Component.literal(texto), !error);
            }
        });
    }

    private static void enviarBytes(int envio, byte[] bytes) {
        for (int desde = 0; desde < bytes.length; desde += RedDeFotos.PEDAZO) {
            int hasta = Math.min(bytes.length, desde + RedDeFotos.PEDAZO);
            PacketDistributor.sendToServer(new RedDeFotos.Pedazo(envio, Arrays.copyOfRange(bytes, desde, hasta)));
        }
    }

    static Textura miniatura(int album) {
        if (album <= 0) {
            return null;
        }
        Textura ya = miniaturas.get(album);
        if (ya != null) {
            return ya;
        }
        Clave clave = new Clave(album, true);
        if (pedidas.add(clave)) {
            PacketDistributor.sendToServer(new RedDeFotos.Traer(album, true));
        }
        return null;
    }

    static List<byte[]> completo(int album) {
        if (album <= 0) {
            return null;
        }
        List<byte[]> ya = completos.get(album);
        if (ya != null) {
            return ya;
        }
        Clave clave = new Clave(album, false);
        if (pedidas.add(clave)) {
            PacketDistributor.sendToServer(new RedDeFotos.Traer(album, false));
        }
        return null;
    }

    static void recibirTrozo(RedDeFotos.Trozo trozo) {
        Clave clave = new Clave(trozo.album(), trozo.miniatura());
        if (trozo.total() <= 0) {
            bajando.remove(clave);
            return;
        }
        Armado armado = bajando.computeIfAbsent(clave, c -> new Armado(trozo.total()));
        int copia = Math.min(trozo.datos().length, armado.datos.length - trozo.desde());
        if (copia > 0 && trozo.desde() >= 0) {
            System.arraycopy(trozo.datos(), 0, armado.datos, trozo.desde(), copia);
            armado.recibidos += copia;
        }
        if (armado.recibidos < armado.datos.length) {
            return;
        }
        bajando.remove(clave);
        if (trozo.miniatura()) {
            Textura tex = decodificar(armado.datos, 200, "rebalia_mini");
            if (tex != null) {
                Textura previa = miniaturas.put(trozo.album(), tex);
                if (previa != null) {
                    previa.cerrar();
                }
            }
        } else {
            try {
                completos.put(trozo.album(), Album.separar(armado.datos));
            } catch (IllegalArgumentException error) {
                REGISTRO.warn("Álbum dañado {}", trozo.album(), error);
            }
        }
    }

    static Textura decodificar(byte[] jpeg, int maxLado, String prefijo) {
        try {
            BufferedImage leida = ImageIO.read(new ByteArrayInputStream(jpeg));
            if (leida == null) {
                return null;
            }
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
            DynamicTexture din = new DynamicTexture(nativa);
            din.upload();
            ResourceLocation id = Minecraft.getInstance().getTextureManager().register(prefijo, din);
            return new Textura(id, din, w, h);
        } catch (IOException error) {
            REGISTRO.warn("No se pudo decodificar JPEG", error);
            return null;
        }
    }

    static byte[] comprimir(BufferedImage origen, int maxLado, int maxBytes) {
        BufferedImage img = escalar(origen, maxLado);
        for (float calidad = 0.78f; calidad >= 0.25f; calidad -= 0.13f) {
            byte[] salida = aJpeg(img, calidad);
            if (salida != null && salida.length <= maxBytes) {
                return salida;
            }
        }
        if (maxLado > 160) {
            return comprimir(img, Math.max(120, maxLado * 2 / 3), maxBytes);
        }
        return aJpeg(img, 0.2f);
    }

    static byte[] aJpeg(BufferedImage img, float calidad) {
        Iterator<ImageWriter> it = ImageIO.getImageWritersByFormatName("jpg");
        if (!it.hasNext()) {
            return null;
        }
        ImageWriter writer = it.next();
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(salida)) {
            writer.setOutput(ios);
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(Math.clamp(calidad, 0.1f, 0.95f));
            writer.write(null, new IIOImage(img, null, null), param);
            return salida.toByteArray();
        } catch (IOException error) {
            return null;
        } finally {
            writer.dispose();
        }
    }

    static BufferedImage escalar(BufferedImage origen, int maxLado) {
        int w = origen.getWidth();
        int h = origen.getHeight();
        int mayor = Math.max(w, h);
        if (mayor <= maxLado) {
            if (origen.getType() == BufferedImage.TYPE_INT_RGB) {
                return origen;
            }
            BufferedImage rgb = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = rgb.createGraphics();
            g.drawImage(origen, 0, 0, null);
            g.dispose();
            return rgb;
        }
        float factor = maxLado / (float) mayor;
        int nw = Math.max(1, Math.round(w * factor));
        int nh = Math.max(1, Math.round(h * factor));
        BufferedImage res = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = res.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(origen, 0, 0, nw, nh, null);
        g.dispose();
        return res;
    }

    static String haceTexto(long seg) {
        if (seg < 0) {
            return "";
        }
        if (seg < 60) {
            return "ahora";
        }
        if (seg < 3600) {
            return (seg / 60) + " min";
        }
        if (seg < 86400) {
            return (seg / 3600) + " h";
        }
        return (seg / 86400) + " d";
    }

    public static void limpiar() {
        pedidas.clear();
        bajando.clear();
        completos.clear();
        miniaturas.values().forEach(Textura::cerrar);
        miniaturas.clear();
    }
}
