package rebalia.mod.dialogo.condiciones;

import java.util.List;
import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.mente.Interior;

/** «puede_contar: chisme»: que el NPC tenga algo así que decirle al jugador. Va junto a su hueco, como «{chisme}». */
public record PuedeContar(List<String> temas) implements Condicion {
    public static Condicion leer(Lectura lectura) {
        return new PuedeContar(lectura.unoDe("puede_contar", Interior.TEMAS));
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        var interior = contexto.interior();
        return interior != null && temas.stream().allMatch(interior::puedeContar);
    }
}
