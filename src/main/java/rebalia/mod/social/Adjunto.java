package rebalia.mod.social;

/**
 * Lo que trae una foto o un video, para saber qué dibujar antes de bajarlo.
 *
 * @param album      lo que se pide en {@link RedDeFotos.Traer}, o 0 si no hay foto
 * @param cuadros    1 si es una foto, más si es un video
 * @param porSegundo cuántos cuadros por segundo, o 0
 * @param peso       cuántos bytes hay que bajar para verla entera
 */
public record Adjunto(int album, int cuadros, int porSegundo, int ancho, int alto, int peso) {
    public static final Adjunto NINGUNO = new Adjunto(0, 0, 0, 0, 0, 0);

    public boolean hay() {
        return album != 0;
    }

    public boolean esVideo() {
        return cuadros > 1;
    }
}
