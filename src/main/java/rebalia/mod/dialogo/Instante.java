package rebalia.mod.dialogo;

/**
 * Un momento, medido de tres formas.
 *
 * @param hora  la hora del mundo contada desde el primer día; puede retroceder si alguien usa /time
 * @param ticks los que lleva corriendo el mundo; nunca retroceden
 * @param real  milisegundos del reloj de la computadora
 */
public record Instante(long hora, long ticks, long real) {
}
