package rebalia.mod.mente;

/**
 * Lo que el dueño del servidor decide sobre la mente.
 *
 * @param amores    si enamorarse trae consecuencias: celos, familias que se oponen…
 * @param pena      de 0 a 1, qué tan probable es cada día que muera de tristeza quien lleva mucho tiempo en crisis
 * @param aguanta   cuántos días en crisis, sin que nadie lo consuele, antes de que eso pueda pasar
 * @param entrePenas cuántos días pasan, como poco, entre una muerte así y la siguiente en todo el pueblo
 */
public record Limites(boolean amores, double pena, int aguanta, int entrePenas) {
    public static final Limites NORMALES = new Limites(true, 0.05, 10, 30);
}
