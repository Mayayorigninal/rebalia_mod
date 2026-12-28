package rebalia.mod.mente;

import java.util.Objects;

/**
 * Algo que alguien recuerda y que le hizo sentir algo.
 *
 * @param hecho   qué pasó; es el id de un {@link Hecho}
 * @param suceso  el número del {@link Suceso}, o 0 si es algo de todos los días
 * @param quien   la persona que cree que lo causó, o null
 * @param victima a quién le pasó, o null si a quien lo recuerda
 * @param segunda otra emoción que también siente, o null
 * @param fuerza  de 0 a 100, en ese momento
 * @param cuando  en ticks del {@link Calendario} de quien lo causó
 * @param veces   cuántas veces pasó lo mismo en esos días
 */
public record Vivencia(String hecho, int suceso, String quien, String victima, Via via, Emocion emocion, Emocion segunda,
                       double fuerza, long cuando, int veces) {
    /** El orden no debe cambiar: se guarda como número. */
    public enum Via { VIVIDO, VISTO, OIDO }

    boolean esLoMismo(String otroHecho, String otroQuien, String otraVictima, Via otraVia) {
        return hecho.equals(otroHecho) && Objects.equals(quien, otroQuien) && Objects.equals(victima, otraVictima) && via == otraVia;
    }

    Vivencia perdonada(double queda) {
        return new Vivencia(hecho, suceso, quien, victima, via, emocion, segunda, fuerza * queda, cuando, veces);
    }

    Vivencia otraVez(int nuevoSuceso, double nuevaFuerza, Emocion nueva, Emocion otra, long ahora) {
        return new Vivencia(hecho, nuevoSuceso, quien, victima, via, nueva, otra, nuevaFuerza, ahora, veces + 1);
    }
}
