package rebalia.mod.datos;

import java.util.Random;

/** Azar que siempre da lo mismo para el mismo NPC: así nadie cambia de cara ni de rutina al reiniciar. */
public final class Semilla {
    private Semilla() {
    }

    public static long de(String texto, long... extras) {
        long semilla = 1125899906842597L;
        for (int i = 0; i < texto.length(); i++) {
            semilla = 31 * semilla + texto.charAt(i);
        }
        for (long extra : extras) {
            semilla = mezclar(semilla) + extra;
        }
        return mezclar(semilla);
    }

    public static Random azar(String texto, long... extras) {
        return new Random(de(texto, extras));
    }

    // Mezcla final de SplitMix64: dos textos parecidos dan números muy distintos.
    private static long mezclar(long z) {
        z = (z ^ z >>> 30) * 0xbf58476d1ce4e5b9L;
        z = (z ^ z >>> 27) * 0x94d049bb133111ebL;
        return z ^ z >>> 31;
    }
}
