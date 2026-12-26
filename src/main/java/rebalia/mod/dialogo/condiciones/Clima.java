package rebalia.mod.dialogo.condiciones;

import java.util.List;
import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;

/** «clima: lluvia», o varios en una lista. */
public record Clima(List<String> cuales) implements Condicion {
    private static final List<String> CLIMAS = List.of("despejado", "lluvia", "tormenta");

    public static Condicion leer(Lectura lectura) {
        return new Clima(lectura.unoDe("clima", CLIMAS));
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        return cuales.contains(contexto.clima());
    }
}
