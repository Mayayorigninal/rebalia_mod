package rebalia.mod.apariencia;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Set;
import javax.imageio.ImageIO;

/**
 * Un PNG de skin que trajo alguien de fuera. Antes de abrirlo se mira cuánto mide, y de lo que trae solo se usan los
 * píxeles: así un archivo hecho con mala intención no puede llenar la memoria ni guardar otra cosa.
 *
 * @param pixeles 64×64 colores 0xAARRGGBB, siempre con los brazos de cuatro píxeles
 * @param delgado si venía con los brazos de tres
 */
public record Dibujo(int[] pixeles, boolean delgado) {
    /** Lo que puede pesar. Una skin normal pesa menos de 5,000. */
    public static final int PESO_MAXIMO = 256_000;
    private static final int LADO = Prenda.LADO;
    private static final long FIRMA = 0x89504E470D0A1A0AL;
    /** Los trozos de un PNG que hacen falta para ver sus colores. */
    private static final Set<String> TROZOS = Set.of("IHDR", "PLTE", "tRNS", "IDAT", "IEND");
    /** Dónde empieza cada brazo, por dentro y por fuera. Cada uno ocupa 16×16. */
    private static final int[][] BRAZOS = {{40, 16}, {40, 32}, {32, 48}, {48, 48}};

    /** @throws IllegalArgumentException si no sirve, con la explicación */
    public static Dibujo leer(byte[] png) {
        BufferedImage imagen = abrir(png);
        int[] pixeles = new int[LADO * LADO];
        imagen.getRGB(0, 0, LADO, imagen.getHeight(), pixeles, 0, LADO);
        if (imagen.getHeight() == LADO / 2) {
            completar(pixeles);
        }
        boolean delgado = esDelgado(pixeles);
        if (delgado) {
            ensanchar(pixeles);
        }
        return new Dibujo(pixeles, delgado);
    }

    /** El mismo dibujo, con sus medidas y sus brazos, y sin nada más que sus colores. */
    public static byte[] limpiar(byte[] png) {
        BufferedImage imagen = abrir(png);
        return escribir(imagen.getRGB(0, 0, LADO, imagen.getHeight(), null, 0, LADO));
    }

    private static BufferedImage abrir(byte[] png) {
        if (png.length > PESO_MAXIMO) {
            throw new IllegalArgumentException("la imagen pesa " + png.length / 1000 + " KB y el máximo son " + PESO_MAXIMO / 1000);
        }
        BufferedImage imagen;
        try {
            imagen = ImageIO.read(new ByteArrayInputStream(soloLosColores(png)));
        } catch (IOException | RuntimeException error) {
            if (error instanceof IllegalArgumentException conExplicacion) {
                throw conExplicacion;
            }
            throw new IllegalArgumentException("la imagen está dañada. Ábrela en un editor de dibujo y guárdala otra vez como PNG", error);
        }
        if (imagen == null) {
            throw new IllegalArgumentException("la imagen está dañada. Ábrela en un editor de dibujo y guárdala otra vez como PNG");
        }
        return imagen;
    }

    /** El mismo PNG sin textos, fechas ni perfiles de color. Aquí se rechaza lo que no mide lo que debe. */
    private static byte[] soloLosColores(byte[] png) {
        ByteBuffer entrada = ByteBuffer.wrap(png);
        if (png.length < 33 || entrada.getLong() != FIRMA) {
            throw new IllegalArgumentException("no es una imagen PNG");
        }
        int ancho = entrada.getInt(16);
        int alto = entrada.getInt(20);
        if (ancho != LADO || alto != LADO && alto != LADO / 2) {
            throw new IllegalArgumentException("la imagen mide " + ancho + "×" + alto + " y debe medir 64×64, como una skin de Minecraft");
        }
        ByteBuffer salida = ByteBuffer.allocate(png.length);
        salida.putLong(FIRMA);
        while (entrada.remaining() >= 12) {
            int inicio = entrada.position();
            int largo = entrada.getInt();
            byte[] nombre = new byte[4];
            entrada.get(nombre);
            if (largo < 0 || largo > entrada.remaining() - 4) {
                break;
            }
            if (TROZOS.contains(new String(nombre, StandardCharsets.US_ASCII))) {
                salida.put(png, inicio, largo + 12);
            }
            entrada.position(inicio + largo + 12);
        }
        return Arrays.copyOf(salida.array(), salida.position());
    }

    /** En un PNG nuevo, tal como están. */
    public static byte[] escribir(int[] pixeles) {
        int alto = pixeles.length / LADO;
        var imagen = new BufferedImage(LADO, alto, BufferedImage.TYPE_INT_ARGB);
        imagen.setRGB(0, 0, LADO, alto, pixeles, 0, LADO);
        var salida = new ByteArrayOutputStream();
        try {
            ImageIO.write(imagen, "png", salida);
        } catch (IOException noPasa) {
            throw new IllegalStateException(noPasa);
        }
        return salida.toByteArray();
    }

    /** Las skins de antes medían 64×32 y usaban el mismo brazo y la misma pierna de los dos lados. */
    private static void completar(int[] pixeles) {
        voltear(pixeles, 0, 16, 16, 48);
        voltear(pixeles, 40, 16, 32, 48);
        // En ellas, un sombrero sin nada transparente es que no llevaban.
        for (int y = 0; y < 16; y++) {
            for (int x = 32; x < 64; x++) {
                if (pixeles[y * LADO + x] >>> 24 < 128) {
                    return;
                }
            }
        }
        for (int y = 0; y < 16; y++) {
            Arrays.fill(pixeles, y * LADO + 32, y * LADO + 64, 0);
        }
    }

    /** Copia un brazo o una pierna como en un espejo: lo que miraba a la derecha mira a la izquierda. */
    private static void voltear(int[] pixeles, int deX, int deY, int aX, int aY) {
        for (int y = 0; y < 16; y++) {
            for (int x = y < 4 ? 4 : 0; x < (y < 4 ? 12 : 16); x++) {
                int origen = y < 4 && x >= 8 ? 19 - x : x < 12 ? 11 - x : 27 - x;
                pixeles[(aY + y) * LADO + aX + x] = pixeles[(deY + y) * LADO + deX + origen];
            }
        }
    }

    /** Con brazos de tres píxeles, las dos últimas columnas de cada brazo no se usan. */
    private static boolean esDelgado(int[] pixeles) {
        boolean hayManga = false;
        for (int[] brazo : BRAZOS) {
            for (int y = brazo[1] + 4; y < brazo[1] + 16; y++) {
                int fila = y * LADO + brazo[0];
                if (seVe(pixeles[fila + 14]) || seVe(pixeles[fila + 15])) {
                    return false;
                }
                hayManga |= seVe(pixeles[fila + 12]) || seVe(pixeles[fila + 13]);
            }
        }
        return hayManga;
    }

    private static boolean seVe(int pixel) {
        return pixel >>> 24 != 0;
    }

    /** Lo contrario de lo que hace {@link Compositor} con los brazos delgados: repite una columna de cada cara angosta. */
    private static void ensanchar(int[] pixeles) {
        for (int[] brazo : BRAZOS) {
            for (int y = brazo[1]; y < brazo[1] + 16; y++) {
                int fila = y * LADO + brazo[0];
                int[] antes = Arrays.copyOfRange(pixeles, fila, fila + 16);
                int[] quedan = y < brazo[1] + 4 ? new int[] {0, 1, 2, 3, 4, 5, 5, 6, 7, 8, 8, 9, 14, 14, 14, 14}
                        : new int[] {0, 1, 2, 3, 4, 5, 5, 6, 7, 8, 9, 10, 11, 12, 12, 13};
                for (int x = 0; x < 16; x++) {
                    pixeles[fila + x] = antes[quedan[x]];
                }
            }
        }
    }

    /** Si dibuja la cara entera: entonces no es ropa, es una skin completa. */
    public boolean tapaLaCara() {
        int cubiertos = 0;
        for (int y = 8; y < 16; y++) {
            for (int x = 8; x < 16; x++) {
                cubiertos += pixeles[y * LADO + x] >>> 24 == 255 ? 1 : 0;
            }
        }
        return cubiertos == 64;
    }

    /** Si solo dibuja en la cabeza, como un peinado o un sombrero. */
    public boolean soloCabeza() {
        for (int i = LADO * 16; i < pixeles.length; i++) {
            if (seVe(pixeles[i])) {
                return false;
            }
        }
        return true;
    }

    /** Si solo tiene grises. El pelo así se tiñe del color del NPC; si trae sus propios colores, se respetan. */
    static boolean esGris(int[] pixeles) {
        for (int pixel : pixeles) {
            int rojo = pixel >> 16 & 255;
            int verde = pixel >> 8 & 255;
            int azul = pixel & 255;
            if (seVe(pixel) && (Math.abs(rojo - verde) > 6 || Math.abs(verde - azul) > 6)) {
                return false;
            }
        }
        return true;
    }
}
