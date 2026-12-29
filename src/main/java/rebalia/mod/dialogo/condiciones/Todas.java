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
    public List<String> explicar(Contexto contexto) {
        return condiciones.stream().flatMap(una -> una.explicar(contexto).stream()).toList();
    }

    @Override
    public String vozQuePide() {
        return condiciones.stream().map(Condicion::vozQuePide).filter(una -> !una.isEmpty()).findFirst().orElse("");
    }

    @Override
    public int peso() {
        return condiciones.stream().mapToInt(Condicion::peso).sum();
    }
}
