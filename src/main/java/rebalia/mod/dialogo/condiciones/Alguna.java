package rebalia.mod.dialogo.condiciones;

import java.util.List;
import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;

/** «alguna: [...]»: basta con que se cumpla una. */
public record Alguna(List<Condicion> condiciones) implements Condicion {
    public static Condicion leer(Lectura lectura) {
        return new Alguna(lectura.condiciones("alguna"));
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        return condiciones.stream().anyMatch(una -> una.seCumple(contexto));
    }

    @Override
    public boolean esParaDormidos() {
        return condiciones.stream().anyMatch(Condicion::esParaDormidos);
    }
}
