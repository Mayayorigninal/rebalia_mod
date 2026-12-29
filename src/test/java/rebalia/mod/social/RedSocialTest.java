package rebalia.mod.social;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** Las reglas de las fotos, la red social y los mensajes, sin Minecraft. */
class RedSocialTest {
    private static final UUID ANA = new UUID(1, 1);
    private static final UUID BETO = new UUID(1, 2);
    private static final Autor DE_ANA = new Autor(Autor.jugador(ANA), "Ana");
    private static final Autor MARTA = new Autor("marta", "Marta");

    private static byte[] jpeg(int ancho, int alto) throws IOException {
        var imagen = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < ancho; x++) {
            for (int y = 0; y < alto; y++) {
                imagen.setRGB(x, y, x * 7919 + y * 104_729);
            }
        }
        var salida = new ByteArrayOutputStream();
        ImageIO.write(imagen, "jpg", salida);
        return salida.toByteArray();
    }

    private static Adjunto foto(int album, int peso) {
        return new Adjunto(album, 1, 0, 10, 10, peso);
    }

    @Test
    void unaImagenSeLimpiaYSeVeIgual() throws IOException {
        byte[] buena = jpeg(48, 96);
        // Un comentario metido después del principio, y algo escondido al final.
        byte[] secreto = "secreto".getBytes(StandardCharsets.US_ASCII);
        var sucia = new ByteArrayOutputStream();
        sucia.write(buena, 0, 2);
        sucia.write(new byte[] {(byte) 0xFF, (byte) 0xFE, 0, (byte) (secreto.length + 2)});
        sucia.write(secreto);
        sucia.write(buena, 2, buena.length - 2);
        sucia.write(secreto);
        Fotograma limpia = Fotograma.leer(sucia.toByteArray());
        assertEquals(48, limpia.ancho());
        assertEquals(96, limpia.alto());
        assertFalse(new String(limpia.jpeg(), StandardCharsets.ISO_8859_1).contains("secreto"));
        BufferedImage antes = ImageIO.read(new ByteArrayInputStream(buena));
        BufferedImage ahora = ImageIO.read(new ByteArrayInputStream(limpia.jpeg()));
        assertNotNull(ahora);
        assertEquals(antes.getRGB(20, 50), ahora.getRGB(20, 50));
    }

    @Test
    void loQueNoEsUnaImagenNoPasa() throws IOException {
        byte[] buena = jpeg(32, 32);
        assertThrows(IllegalArgumentException.class, () -> Fotograma.leer(new byte[0]));
        assertThrows(IllegalArgumentException.class, () -> Fotograma.leer("hola, no soy una foto".getBytes(StandardCharsets.US_ASCII)));
        // Cortada en cualquier lado se rechaza, y nunca truena de otra forma.
        for (int largo = 0; largo < buena.length; largo++) {
            byte[] cortada = Arrays.copyOf(buena, largo);
            assertThrows(IllegalArgumentException.class, () -> Fotograma.leer(cortada), "con " + largo);
        }
        assertThrows(IllegalArgumentException.class, () -> Fotograma.leer(jpeg(2000, 1000)));
    }

    @Test
    void unAlbumSeSeparaIgual() {
        var cuadros = List.of(new byte[] {1, 2, 3}, new byte[0], new byte[] {4});
        byte[] junto = Album.juntar(cuadros);
        List<byte[]> otra = Album.separar(junto);
        assertEquals(3, otra.size());
        assertArrayEquals(cuadros.getFirst(), otra.getFirst());
        assertArrayEquals(cuadros.getLast(), otra.getLast());
        assertThrows(IllegalArgumentException.class, () -> Album.separar(Arrays.copyOf(junto, junto.length - 1)));
        assertThrows(IllegalArgumentException.class, () -> Album.separar(new byte[] {0}));
    }

    @Test
    void elMuroSeVePorHojas() {
        var muro = new Muro();
        for (int i = 0; i < 6; i++) {
            muro.publicar(i % 2 == 0 ? DE_ANA : MARTA, "n" + i, Adjunto.NINGUNO, i);
        }
        var primera = muro.hoja(0, autor -> true, 4);
        assertEquals(List.of("n5", "n4", "n3", "n2"), primera.stream().map(Muro.Entrada::texto).toList());
        assertEquals(List.of("n1", "n0"), muro.hoja(primera.getLast().id(), autor -> true, 4).stream().map(Muro.Entrada::texto).toList());
        assertEquals(List.of("n4", "n2", "n0"), muro.hoja(0, autor -> !autor.esVecino(), 4).stream().map(Muro.Entrada::texto).toList());
    }

    @Test
    void losVecinosNoEmpujanLoDeLosJugadores() {
        var muro = new Muro();
        muro.publicar(DE_ANA, "vieja", foto(1, 100), 0);
        for (int i = 0; i < 20; i++) {
            muro.publicar(MARTA, "hola", Adjunto.NINGUNO, i);
        }
        assertEquals(15, muro.recortar(5, 1000).size());
        assertEquals("vieja", muro.todas().getLast().texto());
        // Las fotos más viejas se van cuando ya no caben.
        muro.publicar(DE_ANA, "nueva", foto(2, 950), 30);
        var fuera = muro.recortar(5, 1000);
        assertEquals(List.of(1), fuera.stream().map(una -> una.adjunto().album()).toList());
    }

    @Test
    void reaccionarAvisaUnaSolaVez() {
        var entrada = new Muro().publicar(DE_ANA, "hola", Adjunto.NINGUNO, 0);
        assertTrue(entrada.reaccionar("marta", 1));
        assertFalse(entrada.reaccionar("marta", 2));
        assertFalse(entrada.reaccionar("marta", -1));
        assertFalse(entrada.reaccionar("marta", 1), "quitar y poner no vuelve a avisar");
        assertFalse(entrada.reaccionar(DE_ANA.quien(), 1), "lo suyo no se avisa");
        assertEquals(Map.of("marta", 1, DE_ANA.quien(), 1), entrada.reacciones());
        for (int i = 0; i < Muro.COMENTARIOS + 5; i++) {
            entrada.comentar(MARTA, "c" + i, i);
        }
        assertEquals(Muro.COMENTARIOS, entrada.cuantosComentan(true));
        assertEquals("c5", entrada.comentarios().getFirst().texto());
        assertTrue(entrada.quitarComentario(entrada.comentarios().getLast().id()));
        assertFalse(entrada.quitarComentario(1));
    }

    @Test
    void losMensajesEsperan() {
        var todas = new Conversaciones(Map.of());
        assertNull(todas.escribir(ANA, BETO, "hola", Adjunto.NINGUNO, 0));
        todas.escribir(ANA, BETO, "", foto(7, 600), 1);
        todas.escribir(BETO, ANA, "", foto(8, 600), 2);
        assertEquals(2, todas.sinLeer(BETO));
        assertEquals(3, todas.una(BETO, ANA).mensajes().size());
        assertTrue(todas.leer(BETO, ANA));
        assertFalse(todas.leer(BETO, ANA));
        assertEquals(1, todas.sinLeer(ANA));
        assertTrue(todas.puedeVer(BETO, 7));
        assertFalse(todas.puedeVer(new UUID(1, 9), 7));
        // La foto más vieja se pierde, y lo escrito no.
        assertEquals(List.of(7), todas.recortar(1000));
        assertEquals("hola", todas.una(ANA, BETO).mensajes().getFirst().texto());
        assertFalse(todas.puedeVer(BETO, 7));
    }
}
