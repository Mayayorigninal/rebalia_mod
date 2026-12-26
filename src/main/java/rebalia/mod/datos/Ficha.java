package rebalia.mod.datos;

import java.util.List;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.dialogo.Dialogo;
import rebalia.mod.dialogo.Repertorio;

/**
 * Un NPC tal como lo describe su archivo, con los lugares de su agenda ya cambiados por puntos del mapa.
 *
 * @param velocidad bloques por tick al caminar
 * @param mano      objeto que lleva cuando su agenda no dice otro, o null
 * @param pasos     su día, ordenado por hora; nunca está vacío
 * @param dialogo   lo que dice al hablarle, o null si no contesta
 * @param repertorios lo que dice sin que le hablen: lo suyo, y lo que dicen todos
 */
public record Ficha(String id, String nombre, String titulo, String mundo, double velocidad, String mano,
                    Apariencia apariencia, int variacion, List<Paso> pasos, Dialogo dialogo,
                    List<Repertorio> repertorios) {
    /** En «mano», para que suelte lo que llevaba. */
    public static final String NADA = "nada";

    /** @param puntos nombres de puntos que existen en el mapa; más de uno solo al pasear */
    public record Paso(int hora, Actividad actividad, List<String> puntos, int pausaMinima, int pausaMaxima,
                       String mano) {
    }
}
