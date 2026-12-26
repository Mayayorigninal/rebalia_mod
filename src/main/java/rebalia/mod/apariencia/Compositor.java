package rebalia.mod.apariencia;

import java.util.function.Function;

/**
 * Pinta en una sola textura de 64×64 el cuerpo, los ojos, la ropa y el pelo, para que dibujar a un NPC
 * cueste lo mismo que dibujar a un jugador. Trabaja con colores 0xAARRGGBB y no usa nada de Minecraft.
 *
 * <p>
 * Origen: MCA Reborn (GPL-3.0). El orden de las capas y las mezclas vienen de SkinExporter, los ojos
 * de EyeTextureLayers y los brazos delgados de SkinPorter.
 */
public final class Compositor {
    public static final int LADO = 64;
    private static final int BLANCO = 0xFFFFFF;
    private static final int OPACO = 0xFF000000;
    /** Los ojos marcan con esta transparencia los píxeles que cambian de color. */
    private static final int MARCA = 254;

    /** Las partes de afuera del modelo: pelo o sombrero, chaqueta, mangas y pantalón. */
    public enum Capa {
        CABEZA(32, 0, 32, 16), CUERPO(16, 32, 24, 16), BRAZO_DERECHO(40, 32, 16, 16),
        BRAZO_IZQUIERDO(48, 48, 16, 16), PIERNA_DERECHA(0, 32, 16, 16), PIERNA_IZQUIERDA(0, 48, 16, 16);

        private final int x;
        private final int y;
        private final int ancho;
        private final int alto;

        Capa(int x, int y, int ancho, int alto) {
            this.x = x;
            this.y = y;
            this.ancho = ancho;
            this.alto = alto;
        }

        /** Si ese dibujo tiene algo en esta capa. Las vacías no se mandan a la tarjeta de video. */
        public boolean tieneAlgo(int[] pixeles) {
            for (int fila = y; fila < y + alto; fila++) {
                for (int columna = x; columna < x + ancho; columna++) {
                    if (pixeles[fila * LADO + columna] >>> 24 >= 26) {
                        return true;
                    }
                }
            }
            return false;
        }
    }

    private final Function<String, int[]> dibujos;
    private final int[] lienzo = new int[LADO * LADO];

    private Compositor(Function<String, int[]> dibujos) {
        this.dibujos = dibujos;
    }

    /**
     * @param dibujos da los píxeles de una parte, como «ropa/mujer/panadero/2», o null si no existe o no lleva
     */
    public static int[] componer(Apariencia apariencia, boolean ojosCerrados, Function<String, int[]> dibujos) {
        return new Compositor(dibujos).componer(apariencia, ojosCerrados);
    }

    private int[] componer(Apariencia apariencia, boolean ojosCerrados) {
        encimar(dibujos.apply(apariencia.piel()), apariencia.colorPiel());
        ojos(dibujos.apply(ojosCerrados ? "ojos/cerrados" : apariencia.ojos()), apariencia);
        encimar(dibujos.apply(apariencia.ropa()), BLANCO);
        for (String capa : apariencia.pelo()) {
            int[] dibujo = dibujos.apply(capa);
            boolean conSuColor = Prenda.esPropia(capa) && dibujo != null && !Dibujo.esGris(dibujo);
            encimar(dibujo, conSuColor ? BLANCO : apariencia.colorPelo());
        }
        if (apariencia.brazosDelgados()) {
            adelgazar(40, 20);
            adelgazar(40, 36);
            adelgazar(32, 52);
            adelgazar(48, 52);
        }
        return lienzo;
    }

    private void encimar(int[] dibujo, int color) {
        if (dibujo != null) {
            for (int i = 0; i < lienzo.length; i++) {
                lienzo[i] = mezclar(lienzo[i], tenir(dibujo[i], color));
            }
        }
    }

    private static int tenir(int pixel, int color) {
        if (color == BLANCO) {
            return pixel;
        }
        int rojo = (pixel >> 16 & 255) * (color >> 16 & 255) / 255;
        int verde = (pixel >> 8 & 255) * (color >> 8 & 255) / 255;
        int azul = (pixel & 255) * (color & 255) / 255;
        return pixel & OPACO | rojo << 16 | verde << 8 | azul;
    }

    private static int mezclar(int abajo, int arriba) {
        int alfa = arriba >>> 24;
        if (alfa == 255) {
            return arriba;
        }
        if (alfa == 0) {
            return abajo;
        }
        int alfaAbajo = (abajo >>> 24) * (255 - alfa) / 255;
        int total = alfa + alfaAbajo;
        int resultado = total << 24;
        for (int corrimiento = 0; corrimiento <= 16; corrimiento += 8) {
            int canal = ((arriba >> corrimiento & 255) * alfa + (abajo >> corrimiento & 255) * alfaAbajo) / total;
            resultado |= canal << corrimiento;
        }
        return resultado;
    }

    private void ojos(int[] dibujo, Apariencia apariencia) {
        if (dibujo == null) {
            return;
        }
        int mitad = mitad(dibujo);
        for (int y = 0; y < LADO; y++) {
            for (int x = 0; x < LADO; x++) {
                int origenY = y;
                if (x >= 8 && x < 16 && y >= 8 && y < 16) {
                    // La altura solo mueve los ojos dentro de la cara.
                    origenY = y - apariencia.alturaOjos();
                    if (origenY < 8 || origenY >= 16) {
                        continue;
                    }
                }
                int color = x >= mitad ? apariencia.colorOjoIzquierdo() : apariencia.colorOjoDerecho();
                int i = y * LADO + x;
                lienzo[i] = mezclar(lienzo[i], iris(dibujo[origenY * LADO + x], color));
            }
        }
    }

    /** Desde qué columna empieza el ojo izquierdo. */
    private static int mitad(int[] dibujo) {
        int menor = LADO;
        int mayor = -1;
        for (int i = 0; i < dibujo.length; i++) {
            if (dibujo[i] >>> 24 != 0) {
                menor = Math.min(menor, i % LADO);
                mayor = Math.max(mayor, i % LADO);
            }
        }
        return menor + (mayor - menor + 1) / 2;
    }

    /** En el dibujo, un píxel marcado solo rojo es la sombra del iris, solo verde su color y solo azul su brillo. */
    private static int iris(int pixel, int color) {
        int rojo = pixel >> 16 & 255;
        int verde = pixel >> 8 & 255;
        int azul = pixel & 255;
        if (pixel >>> 24 != MARCA || (rojo > 0 ? 1 : 0) + (verde > 0 ? 1 : 0) + (azul > 0 ? 1 : 0) != 1) {
            return pixel;
        }
        int resultado = OPACO;
        for (int corrimiento = 0; corrimiento <= 16; corrimiento += 8) {
            int canal = color >> corrimiento & 255;
            int tono = rojo > 0 ? canal * 128 / 255 : azul > 0 ? (canal + 255) / 2 : canal;
            resultado |= tono * (rojo + verde + azul) / 255 << corrimiento;
        }
        return resultado;
    }

    /** Pasa un brazo de cuatro píxeles de ancho a tres, quitando una columna del centro de cada cara angosta. */
    private void adelgazar(int x, int y) {
        quitarColumnas(x, y, 12, 4, 5, 7, 8, 9, 10, 11, 12, 13, 15);
        quitarColumnas(x, y - 4, 4, 4, 5, 7, 8, 9, 11);
    }

    private void quitarColumnas(int x, int y, int alto, int... quedan) {
        for (int fila = y; fila < y + alto; fila++) {
            int inicio = fila * LADO + x;
            for (int i = 0; i < quedan.length; i++) {
                lienzo[inicio + 4 + i] = lienzo[inicio + quedan[i]];
            }
            lienzo[inicio + 4 + quedan.length] = 0;
            lienzo[inicio + 5 + quedan.length] = 0;
        }
    }
}
