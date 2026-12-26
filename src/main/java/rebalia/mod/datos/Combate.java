package rebalia.mod.datos;

import java.util.List;
import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Escrito;
import rebalia.mod.dialogo.Menciones;

/**
 * Cómo pelea un NPC que sabe defenderse. Quien no tiene uno, huye.
 *
 * @param arma     un objeto como en /give, o null si pelea a golpes
 * @param escudo   si lleva uno y se cubre con él
 * @param armadura las piezas que lleva puestas
 * @param ataca    lo que ataca sin que lo provoquen: «monstruos», «jugadores», una criatura o una «#etiqueta» de ellas
 * @param si       lo que debe cumplir un jugador para que lo ataque, si «ataca» dice «jugadores»
 * @param cuida    a cuántos bloques de su lugar llega a pelear
 */
public record Combate(String archivo, String arma, boolean escudo, List<String> armadura, List<String> ataca, Condicion si,
                      int cuida, Menciones menciones) implements Escrito {
    public static final String MONSTRUOS = "monstruos";
    public static final String JUGADORES = "jugadores";
}
