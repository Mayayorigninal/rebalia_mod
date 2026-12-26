package rebalia.pruebas.cliente;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import rebalia.mod.apariencia.Dibujo;

/** Pinta tres prendas inventadas, para probar que se suben: un vestido, una melena gris y una skin de robot. */
final class Dibujos {
    private static final int LADO = 64;
    private final int[] pixeles = new int[LADO * LADO];

    private Dibujos() {
    }

    static void escribir(Path carpeta) throws IOException {
        Files.createDirectories(carpeta);
        Files.write(carpeta.resolve("vestido_de_olas.png"), Dibujo.escribir(vestido()));
        Files.write(carpeta.resolve("melena.png"), Dibujo.escribir(melena()));
        Files.write(carpeta.resolve("robot.png"), Dibujo.escribir(robot()));
        Files.writeString(carpeta.resolve("receta.png"), "Esto es un texto al que alguien le cambió el nombre.");
    }

    private Dibujos pintar(int x, int y, int ancho, int alto, int color) {
        for (int fila = y; fila < y + alto; fila++) {
            for (int columna = x; columna < x + ancho; columna++) {
                // Un poco de sombra en cada píxel, para que se note la forma.
                int sombra = (fila * 7 + columna * 13) % 4 * 6;
                int rojo = Math.max(0, (color >> 16 & 255) - sombra);
                int verde = Math.max(0, (color >> 8 & 255) - sombra);
                int azul = Math.max(0, (color & 255) - sombra);
                pixeles[fila * LADO + columna] = 0xff000000 | rojo << 16 | verde << 8 | azul;
            }
        }
        return this;
    }

    private static int[] vestido() {
        var dibujo = new Dibujos().pintar(16, 20, 24, 12, 0x2f6fb0).pintar(20, 16, 8, 4, 0x2f6fb0)
                .pintar(16, 28, 24, 1, 0xe8d9a0).pintar(40, 20, 16, 5, 0x2f6fb0).pintar(32, 52, 16, 5, 0x2f6fb0)
                .pintar(44, 16, 4, 4, 0x2f6fb0).pintar(36, 48, 4, 4, 0x2f6fb0);
        for (int fila = 0; fila < 8; fila++) {
            int color = fila % 3 == 2 ? 0xe9f1f7 : 0x3f86c8;
            dibujo.pintar(0, 20 + fila, 16, 1, color).pintar(16, 52 + fila, 16, 1, color);
        }
        return dibujo.pixeles;
    }

    private static int[] melena() {
        return new Dibujos().pintar(40, 0, 8, 8, 0xd0d0d0).pintar(32, 8, 8, 8, 0xc0c0c0).pintar(48, 8, 8, 8, 0xc0c0c0)
                .pintar(56, 8, 8, 8, 0xb0b0b0).pintar(40, 8, 8, 2, 0xe0e0e0).pixeles;
    }

    private static int[] robot() {
        var dibujo = new Dibujos().pintar(0, 0, 32, 16, 0x9aa4ab).pintar(0, 16, 56, 16, 0x7d878e).pintar(16, 48, 32, 16, 0x7d878e);
        // Ojos, boca y un foco en el pecho.
        return dibujo.pintar(9, 11, 2, 2, 0x55e0ff).pintar(13, 11, 2, 2, 0x55e0ff).pintar(10, 14, 4, 1, 0x303840)
                .pintar(23, 22, 2, 2, 0xff5040).pixeles;
    }
}
