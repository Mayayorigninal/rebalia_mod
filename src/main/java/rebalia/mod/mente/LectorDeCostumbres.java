package rebalia.mod.mente;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import rebalia.mod.datos.Campos;

/** Lee lo que a alguien le puede importar y en qué se puede creer. */
public final class LectorDeCostumbres {
    private LectorDeCostumbres() {
    }

    /** «familia: su familia», uno por renglón. */
    public static Map<String, String> valores(Campos campos) {
        Map<String, String> todos = new TreeMap<>();
        for (String nombre : List.copyOf(campos.nombres())) {
            todos.put(nombre, campos.textoObligatorio(nombre));
        }
        return todos;
    }

    public static Map<String, Fe> fes(Campos campos) {
        Map<String, Fe> todas = new TreeMap<>();
        for (String id : List.copyOf(campos.nombres())) {
            Campos una = campos.dentro(id);
            if (id.equals(Fe.NINGUNA)) {
                campos.error(campos.linea(id), "«" + id + "» quiere decir que no cree en nada: ponle otro nombre a esa fe");
            } else if (una != null) {
                todas.put(id, new Fe(id, una.textoObligatorio("nombre"), una.siNo("principal", false), capa(una)));
                una.cerrar();
            }
        }
        if (todas.values().stream().filter(Fe::principal).count() > 1) {
            campos.error(campos.linea(), "solo una fe puede llevar «principal: sí»");
        }
        return todas;
    }

    private static Capa capa(Campos campos) {
        Map<Rasgo, Double> rasgos = new HashMap<>();
        LectorDeCaracter.numeros(campos, "rasgos", 50).forEach((nombre, cuanto) -> {
            Rasgo rasgo = Rasgo.conNombre(nombre);
            if (rasgo == null) {
                LectorDeCaracter.noEsRasgo(campos, "rasgos", nombre);
            } else {
                rasgos.put(rasgo, cuanto);
            }
        });
        return new Capa(rasgos, LectorDeCaracter.numeros(campos, "valores", 50));
    }
}
