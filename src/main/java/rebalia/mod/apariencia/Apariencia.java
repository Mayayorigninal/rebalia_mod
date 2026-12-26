package rebalia.mod.apariencia;

import java.util.List;

/**
 * Cómo se ve un NPC, ya resuelto: aquí no queda nada al azar. Viaja del servidor a los jugadores.
 * Las texturas se nombran por su ruta dentro de textures/apariencia, sin «.png».
 *
 * @param piel          el dibujo de la piel, o una skin completa: entonces «ojos» y «ropa» están vacíos
 * @param pelo          capas de pelo, de la que se dibuja primero a la última
 * @param colorPiel     color 0xRRGGBB, igual que los demás colores
 * @param alturaOjos    píxeles que bajan los ojos; negativo los sube
 * @param andar         su forma de caminar
 */
public record Apariencia(boolean mujer, float estatura, float ancho, boolean brazosDelgados,
                         String piel, int colorPiel,
                         String ojos, int colorOjoDerecho, int colorOjoIzquierdo, int alturaOjos,
                         String ropa, List<String> pelo, int colorPelo, Andar andar) {
    public Apariencia {
        pelo = List.copyOf(pelo);
    }

    /** La misma persona con otra ropa. */
    public Apariencia conRopa(String otra) {
        return new Apariencia(mujer, estatura, ancho, brazosDelgados, piel, colorPiel, ojos, colorOjoDerecho, colorOjoIzquierdo,
                alturaOjos, otra, pelo, colorPelo, andar);
    }

    public Apariencia conPelo(List<String> otro) {
        return new Apariencia(mujer, estatura, ancho, brazosDelgados, piel, colorPiel, ojos, colorOjoDerecho, colorOjoIzquierdo,
                alturaOjos, ropa, otro, colorPelo, andar);
    }

    public Apariencia conOjos(String otros) {
        return new Apariencia(mujer, estatura, ancho, brazosDelgados, piel, colorPiel, otros, colorOjoDerecho, colorOjoIzquierdo,
                alturaOjos, ropa, pelo, colorPelo, andar);
    }

    public Apariencia conAndar(Andar otro) {
        return new Apariencia(mujer, estatura, ancho, brazosDelgados, piel, colorPiel, ojos, colorOjoDerecho, colorOjoIzquierdo,
                alturaOjos, ropa, pelo, colorPelo, otro);
    }

    /** Con una skin completa en vez de armada por partes. De lo demás solo quedan sus medidas y cómo camina. */
    public Apariencia conSkin(String skin, boolean delgada) {
        return new Apariencia(mujer, estatura, ancho, delgada, skin, 0xffffff, "", 0, 0, 0, "", List.of(), 0, andar);
    }

    public Apariencia conPiel(String otra) {
        return new Apariencia(mujer, estatura, ancho, brazosDelgados, otra, colorPiel, ojos, colorOjoDerecho, colorOjoIzquierdo,
                alturaOjos, ropa, pelo, colorPelo, andar);
    }
}
