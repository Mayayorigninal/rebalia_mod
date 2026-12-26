package rebalia.mod.dialogo;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/** Lo que los NPCs recuerdan de un jugador, o de todo el servidor. */
public final class Memoria {
    private final Map<String, Recuerdo> recuerdos = new TreeMap<>();
    private final Runnable alCambiar;

    public Memoria() {
        this(Map.of(), () -> { });
    }

    /** @param alCambiar se llama cada vez que algo se anota o se olvida, para saber que hay que guardar */
    public Memoria(Map<String, Recuerdo> guardados, Runnable alCambiar) {
        recuerdos.putAll(guardados);
        this.alCambiar = alCambiar;
    }

    public Map<String, Recuerdo> todo() {
        return Collections.unmodifiableMap(recuerdos);
    }

    /** Null si no lo recuerda. */
    public Recuerdo buscar(String clave) {
        return recuerdos.get(clave);
    }

    /** El número anotado, o 0 si no lo recuerda. */
    public long valor(String clave) {
        Recuerdo recuerdo = recuerdos.get(clave);
        return recuerdo == null ? 0 : recuerdo.valor();
    }

    public void anotar(String clave, long valor, Instante cuando) {
        recuerdos.put(clave, new Recuerdo(valor, cuando));
        alCambiar.run();
    }

    /** Devuelve false si no lo recordaba. */
    public boolean olvidar(String clave) {
        boolean estaba = recuerdos.remove(clave) != null;
        if (estaba) {
            alCambiar.run();
        }
        return estaba;
    }
}
