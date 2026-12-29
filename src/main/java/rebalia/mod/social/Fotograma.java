package rebalia.mod.social;

import java.io.ByteArrayOutputStream;

/**
 * Un JPEG que mandó alguien. De lo que trae solo se queda lo que hace falta para ver la imagen: sin datos de la cámara,
 * comentarios ni nada escondido al final. Se mira cuánto mide sin abrirla, así una imagen con trampa no llena la memoria.
 */
public record Fotograma(int ancho, int alto, byte[] jpeg) {
    /** Más de esto no lo toma ninguna cámara del celular. */
    private static final int PUNTOS = 1_000_000;
    private static final int EMPIEZA = 0xD8;
    private static final int TERMINA = 0xD9;
    private static final int COLORES = 0xDA;
    private static final String MALA = "La imagen llegó dañada. Intenta otra vez";

    /** @throws IllegalArgumentException si no sirve, con la explicación */
    public static Fotograma leer(byte[] jpeg) {
        if (jpeg.length < 4 || byteEn(jpeg, 0) != 0xFF || byteEn(jpeg, 1) != EMPIEZA) {
            throw new IllegalArgumentException(MALA);
        }
        var salida = new ByteArrayOutputStream(jpeg.length);
        salida.write(jpeg, 0, 2);
        int ancho = 0;
        int alto = 0;
        boolean conColores = false;
        int aqui = 2;
        while (true) {
            if (byteEn(jpeg, aqui) != 0xFF) {
                throw new IllegalArgumentException(MALA);
            }
            int cual = byteEn(jpeg, aqui + 1);
            if (cual == TERMINA) {
                salida.write(jpeg, aqui, 2);
                break;
            }
            int fin = aqui + 2 + dosBytes(jpeg, aqui + 2);
            if (fin > jpeg.length || fin < aqui + 4) {
                throw new IllegalArgumentException(MALA);
            }
            if (cual >= 0xC0 && cual <= 0xC2) {
                int colores = byteEn(jpeg, aqui + 9);
                if (ancho != 0 || colores != 1 && colores != 3) {
                    throw new IllegalArgumentException(MALA);
                }
                alto = dosBytes(jpeg, aqui + 5);
                ancho = dosBytes(jpeg, aqui + 7);
                if (ancho == 0 || alto == 0 || (long) ancho * alto > PUNTOS) {
                    throw new IllegalArgumentException("La imagen mide " + ancho + "×" + alto + " y es demasiado grande");
                }
            }
            if (cual == COLORES) {
                conColores = true;
                fin = finDeLosColores(jpeg, fin);
            }
            if (hacenFalta(cual)) {
                salida.write(jpeg, aqui, fin - aqui);
            }
            aqui = fin;
        }
        if (ancho == 0 || !conColores) {
            throw new IllegalArgumentException(MALA);
        }
        return new Fotograma(ancho, alto, salida.toByteArray());
    }

    /** Sus medidas, las tablas para descomprimirla y los colores. */
    private static boolean hacenFalta(int cual) {
        return cual >= 0xC0 && cual <= 0xC2 || cual == 0xC4 || cual == 0xDB || cual == 0xDD || cual == COLORES;
    }

    /** Entre los colores, un 0xFF seguido de 0 o de una marca de reinicio es parte de ellos. */
    private static int finDeLosColores(byte[] jpeg, int desde) {
        for (int i = desde; i + 1 < jpeg.length; i++) {
            int sigue = byteEn(jpeg, i + 1);
            if (byteEn(jpeg, i) == 0xFF && sigue != 0 && sigue != 0xFF && (sigue < 0xD0 || sigue > 0xD7)) {
                return i;
            }
        }
        throw new IllegalArgumentException(MALA);
    }

    private static int byteEn(byte[] datos, int donde) {
        if (donde >= datos.length) {
            throw new IllegalArgumentException(MALA);
        }
        return datos[donde] & 0xFF;
    }

    private static int dosBytes(byte[] datos, int donde) {
        return byteEn(datos, donde) << 8 | byteEn(datos, donde + 1);
    }
}
