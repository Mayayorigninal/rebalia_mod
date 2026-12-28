package rebalia.mod.mente;

import java.util.Objects;

/**
 * Algo que alguien recuerda y que le hizo sentir algo.
 *
 * @param hecho   qué pasó; es el id de un {@link Hecho}
 * @param quien   la persona que lo causó, o null si nadie
 * @param victima a quién le pasó, o null si a quien lo recuerda
 * @param fuerza  de 0 a 100, en ese momento
 * @param cuando  en ticks del {@link Calendario} de quien lo causó
 * @param veces   cuántas veces pasó lo mismo en esos días
 */
public record Vivencia(String hecho, String quien, String victima, Via via, Emocion emocion, double fuerza, long cuando, int veces) {
    /** El orden no debe cambiar: se guarda como número. */
    public enum Via { VIVIDO, VISTO, OIDO }

    boolean esLoMismo(String otroHecho, String otroQuien, Via otraVia) {
        return hecho.equals(otroHecho) && Objects.equals(quien, otroQuien) && via == otraVia;
    }

    Vivencia perdonada(double queda) {
        return new Vivencia(hecho, quien, victima, via, emocion, fuerza * queda, cuando, veces);
    }

    Vivencia otraVez(double nuevaFuerza, Emocion nueva, long ahora) {
        return new Vivencia(hecho, quien, victima, via, nueva, nuevaFuerza, ahora, veces + 1);
    }
}
