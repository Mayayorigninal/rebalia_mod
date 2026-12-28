package rebalia.mod.mente;

/**
 * Algo que se cuenta de boca en boca. Viaja aparte de lo que cada quien siente.
 *
 * @param numero  con el que cada quien recuerda que ya la oyó
 * @param cuando  en ticks del pueblo
 */
public record Noticia(int numero, String hecho, String quien, String victima, long cuando) {
}
