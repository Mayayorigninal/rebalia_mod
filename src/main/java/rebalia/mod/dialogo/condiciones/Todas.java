package rebalia.mod.dialogo.condiciones;

import java.util.List;
import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;

/** «todas: [...]», o una lista a secas: se deben cumplir todas. */
public record Todas(List<Condicion> condiciones) implements Condicion {
    public static Condicion leer(Lectura lectura) {
        return new Todas(lectura.condiciones("todas"));
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        return condiciones.stream().allMatch(una -> una.seCumple(contexto));
    }

    @Override
    public boolean esParaDormidos() {
        return condiciones.stream().anyMatch(Condicion::esParaDormidos);
    }

    @Override
    public int peso() {
        return condiciones.stream().mapToInt(Condicion::peso).sum();
    }
}
