package rebalia.mod.apariencia;

import java.util.List;

/**
 * Cómo se ve un NPC, ya resuelto: aquí no queda nada al azar. Viaja del servidor a los jugadores.
 * Las texturas se nombran por su ruta dentro de textures/apariencia, sin «.png».
 *
 * @param pelo          capas de pelo, de la que se dibuja primero a la última
 * @param colorPiel     color 0xRRGGBB, igual que los demás colores
 * @param alturaOjos    píxeles que bajan los ojos; negativo los sube
 */
public record Apariencia(boolean mujer, float estatura, float ancho, boolean brazosDelgados,
                         String piel, int colorPiel,
                         String ojos, int colorOjoDerecho, int colorOjoIzquierdo, int alturaOjos,
                         String ropa, List<String> pelo, int colorPelo) {
    public Apariencia {
        pelo = List.copyOf(pelo);
    }
}
