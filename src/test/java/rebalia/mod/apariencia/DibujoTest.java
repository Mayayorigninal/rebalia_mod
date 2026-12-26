package rebalia.mod.apariencia;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Los dibujos que trae gente de fuera: se aceptan las skins de todos los tipos y nada más. */
class DibujoTest {
    private static final int ROJO = 0xffc03020;

    /** Una skin con un color distinto en cada píxel, menos las columnas que no usan los brazos delgados. */
    private static int[] skin(boolean delgada) {
        int[] pixeles = new int[64 * 64];
        for (int i = 0; i < pixeles.length; i++) {
            pixeles[i] = 0xff000000 | i * 37;
        }
        if (delgada) {
            for (int[] brazo : new int[][] {{40, 16}, {40, 32}, {32, 48}, {48, 48}}) {
                for (int y = 0; y < 16; y++) {
                    for (int x = y < 4 ? 10 : 14; x < 16; x++) {
                        pixeles[(brazo[1] + y) * 64 + brazo[0] + x] = 0;
                    }
                }
            }
        }
        return pixeles;
    }

    private static String queja(byte[] png) {
        return assertThrows(IllegalArgumentException.class, () -> Dibujo.leer(png)).getMessage();
    }

    @Test
    void unaSkinNormalQuedaIgual() {
        Dibujo leido = Dibujo.leer(Dibujo.escribir(skin(false)));
        assertArrayEquals(skin(false), leido.pixeles());
        assertFalse(leido.delgado());
        assertTrue(leido.tapaLaCara());
    }

    @Test
    void unaDeBrazosDelgadosSeVeIgualAlDibujarla() {
        int[] original = skin(true);
        Dibujo leido = Dibujo.leer(Dibujo.escribir(original));
        assertTrue(leido.delgado());
        var npc = new Apariencia(true, 1, 1, true, "piel", 0, "", 0, 0, 0, "", List.of(), 0, Andar.NORMAL).conSkin("propia/x/1", true);
        int[] pintada = Compositor.componer(npc, false, parte -> parte.equals("propia/x/1") ? leido.pixeles() : null);
        // Los brazos se ensanchan al leerla y se adelgazan al pintarla: cada cara debe acabar donde estaba.
        for (int[] brazo : new int[][] {{40, 16}, {40, 32}, {32, 48}, {48, 48}}) {
            for (int y = 0; y < 16; y++) {
                for (int x = y < 4 ? 4 : 0; x < (y < 4 ? 10 : 14); x++) {
                    int i = (brazo[1] + y) * 64 + brazo[0] + x;
                    assertEquals(original[i], pintada[i], "brazo " + brazo[0] + "," + brazo[1] + " en " + x + "," + y);
                }
            }
        }
    }

    @Test
    void unaSkinDeAntesSeCompleta() {
        int[] vieja = Arrays.copyOf(skin(false), 64 * 32);
        int[] completa = Dibujo.leer(Dibujo.escribir(vieja)).pixeles();
        // El frente de la pierna izquierda es el de la derecha, al revés.
        assertEquals(vieja[20 * 64 + 4], completa[52 * 64 + 23]);
        assertEquals(vieja[20 * 64 + 7], completa[52 * 64 + 20]);
        // Y su lado de afuera, el de afuera de la otra.
        assertEquals(vieja[20 * 64], completa[52 * 64 + 27]);
        assertEquals(0, completa[32], "Un sombrero sin nada transparente es que no llevaba");
    }

    @Test
    void rechazaLoQueNoEsUnaSkin() {
        assertTrue(queja("hola, esto es un texto cualquiera de más de 33 letras".getBytes(StandardCharsets.UTF_8)).contains("no es una imagen PNG"));
        assertTrue(queja(new byte[0]).contains("no es una imagen PNG"));
        assertTrue(queja(new byte[Dibujo.PESO_MAXIMO + 1]).contains("pesa"));
        byte[] png = Dibujo.escribir(skin(false));
        byte[] enorme = png.clone();
        ByteBuffer.wrap(enorme).putInt(16, 60_000).putInt(20, 60_000);
        assertTrue(queja(enorme).contains("60000×60000"));
        assertTrue(queja(Arrays.copyOf(png, 60)).contains("dañada"));
    }

    @Test
    void soloSeQuedanLosColores() {
        byte[] png = Dibujo.escribir(skin(false));
        byte[] secreto = "tEXtnota".getBytes(StandardCharsets.UTF_8);
        ByteBuffer conTexto = ByteBuffer.allocate(png.length + 16);
        conTexto.put(png, 0, 33).putInt(4).put(secreto).putInt(0).put(png, 33, png.length - 33);
        String limpio = new String(Dibujo.limpiar(conTexto.array()), StandardCharsets.ISO_8859_1);
        assertFalse(limpio.contains("tEXt"));
        assertArrayEquals(skin(false), Dibujo.leer(conTexto.array()).pixeles());
    }

    @Test
    void elPeloGrisSeTineYElDeColorNo() {
        int[] gris = new int[64 * 64];
        gris[0] = 0xffffffff;
        int[] rojo = new int[64 * 64];
        rojo[0] = ROJO;
        var npc = new Apariencia(true, 1, 1, false, "", 0, "", 0, 0, 0, "", List.of("propia/a/1"), 0x336699, Andar.NORMAL);
        assertEquals(0xff336699, Compositor.componer(npc, false, parte -> parte.startsWith("propia") ? gris : null)[0]);
        assertEquals(ROJO, Compositor.componer(npc, false, parte -> parte.startsWith("propia") ? rojo : null)[0]);
    }
}
