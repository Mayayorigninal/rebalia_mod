package rebalia.mod.dinero;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Los giros que aún no están a salvo en el archivo de quien los recibe. Uno se queda aquí hasta que ese archivo se
 * guarda: si el servidor se cae antes, se le vuelve a entregar. También sabe cómo se llama quien ya entró alguna vez,
 * para poder mandarle algo aunque no esté.
 */
public final class Buzon {
    private final List<Giro> pendientes;
    private final Map<UUID, String> conocidos;
    private long ultimoDelServidor;

    public Buzon() {
        this(List.of(), Map.of(), 0);
    }

    public Buzon(List<Giro> pendientes, Map<UUID, String> conocidos, long ultimoDelServidor) {
        this.pendientes = new ArrayList<>(pendientes);
        this.conocidos = new TreeMap<>(conocidos);
        this.ultimoDelServidor = ultimoDelServidor;
    }

    public List<Giro> pendientes() {
        return List.copyOf(pendientes);
    }

    public Map<UUID, String> conocidos() {
        return Map.copyOf(conocidos);
    }

    public long ultimoDelServidor() {
        return ultimoDelServidor;
    }

    /** Devuelve false si ya estaba. */
    public boolean dejar(Giro giro) {
        return pendientes.stream().noneMatch(giro::esElMismo) && pendientes.add(giro);
    }

    /** No se pudo guardar el buzón: como si nunca hubiera llegado. */
    public void sacar(Giro giro) {
        pendientes.removeIf(giro::esElMismo);
    }

    /** Un regalo del servidor para alguien que no está. */
    public Giro delServidor(UUID para, String motivo, long cantidad, long reloj) {
        ultimoDelServidor = Math.max(ultimoDelServidor + 1, reloj);
        var giro = new Giro(Giro.DEL_SERVIDOR, ultimoDelServidor, para, motivo, cantidad);
        pendientes.add(giro);
        return giro;
    }

    /** Le entrega lo que tenga. Sigue aquí hasta {@link #yaSeGuardo}. */
    public List<Giro> entregar(UUID para, Cuenta suya) {
        List<Giro> entregados = new ArrayList<>();
        Set<UUID> esperan = new HashSet<>();
        // En orden, porque la cuenta solo recuerda el último de cada quien. Por lo mismo, si uno no cupo, los que siguen
        // de esa persona esperan con él: si pasaran, ese contaría como ya cobrado.
        pendientes.stream().filter(giro -> giro.para().equals(para) && !suya.yaRecibio(giro))
                .sorted(Comparator.comparingLong(Giro::numero)).forEach(giro -> {
                    if (!esperan.contains(giro.de()) && suya.recibir(giro)) {
                        entregados.add(giro);
                    } else {
                        esperan.add(giro.de());
                    }
                });
        return entregados;
    }

    /** Esa cuenta ya está en su archivo con todo lo recibido. Devuelve si algo cambió aquí. */
    public boolean yaSeGuardo(UUID para, Cuenta suya) {
        return pendientes.removeIf(giro -> giro.para().equals(para) && suya.yaRecibio(giro));
    }

    // ---- Conocidos ----

    /** Devuelve si es nuevo o cambió de nombre. */
    public boolean conocer(UUID quien, String nombre) {
        // Un nombre es de una sola persona: quien lo tenía antes ya se llama de otra forma.
        conocidos.entrySet().removeIf(otro -> otro.getValue().equalsIgnoreCase(nombre) && !otro.getKey().equals(quien));
        return !nombre.equals(conocidos.put(quien, nombre));
    }

    /** Null si nadie con ese nombre ha entrado. */
    public UUID buscar(String nombre) {
        return conocidos.entrySet().stream().filter(uno -> uno.getValue().equalsIgnoreCase(nombre))
                .map(Map.Entry::getKey).findFirst().orElse(null);
    }
}
