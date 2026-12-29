package rebalia.mod.llamadas;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Quién le llama a quién. No usa Minecraft: lo que pasa se lo cuenta a su {@link Linea}. */
public final class Centralita {
    /** Cuánto suena antes de darse por perdida, en milisegundos. */
    static final long SUENA = 30_000;

    /** A quién se le avisa cada cambio. */
    public interface Linea {
        /** @param dicho qué acaba de pasar, o vacío */
        void estado(UUID para, Llamada llamada, Fase fase, String dicho);
    }

    private final Linea linea;
    private final Map<UUID, Llamada> enLlamada = new HashMap<>();
    private int siguiente = 1;

    public Centralita(Linea linea) {
        this.linea = linea;
    }

    /** Null si no está en ninguna ni le suena. */
    public Llamada de(UUID quien) {
        return enLlamada.get(quien);
    }

    public Set<Llamada> todas() {
        return new LinkedHashSet<>(enLlamada.values());
    }

    /** Los otros que ya contestaron, o nadie si él todavía no entra. */
    public List<Llamada.Persona> companeros(UUID quien) {
        Llamada suya = enLlamada.get(quien);
        return suya == null || !suya.una(quien).entro ? List.of()
                : suya.personas.values().stream().filter(una -> una.entro && !una.quien.equals(quien)).toList();
    }

    private void contar(Llamada llamada, String dicho) {
        List.copyOf(llamada.personas.keySet()).forEach(una -> linea.estado(una, llamada, llamada.fase(una), dicho));
    }

    /**
     * Le llama, o lo suma a la llamada en la que ya está.
     *
     * @return por qué no se pudo, o null
     */
    public String marcar(UUID de, String suNombre, UUID a, String nombre, int caben, long ahora) {
        Llamada suya = enLlamada.get(de);
        if (de.equals(a)) {
            return "No te puedes llamar a ti";
        }
        if (suya != null && !suya.una(de).entro) {
            return "Primero contesta o rechaza la que está sonando";
        }
        if (enLlamada.containsKey(a)) {
            return enLlamada.get(a) == suya ? nombre + " ya está en esta llamada" : nombre + " está en otra llamada";
        }
        if (suya != null && suya.personas.size() >= caben) {
            return "En una llamada caben " + caben + " personas";
        }
        if (suya == null) {
            suya = new Llamada(siguiente++);
            entra(suya, new Llamada.Persona(de, suNombre, true, ahora));
        }
        entra(suya, new Llamada.Persona(a, nombre, false, ahora));
        contar(suya, "");
        return null;
    }

    private void entra(Llamada llamada, Llamada.Persona persona) {
        llamada.personas.put(persona.quien, persona);
        enLlamada.put(persona.quien, llamada);
    }

    /** @param si false para rechazarla o colgar */
    public void contestar(UUID quien, int llamada, boolean si, long ahora) {
        Llamada suya = enLlamada.get(quien);
        if (suya == null || suya.id() != llamada) {
            return;
        }
        Llamada.Persona persona = suya.una(quien);
        if (!si) {
            sacar(quien, persona.nombre + (persona.entro ? " colgó" : " rechazó la llamada"));
        } else if (!persona.entro) {
            persona.entro = true;
            if (suya.empezo < 0) {
                suya.empezo = ahora;
            }
            contar(suya, "");
        }
    }

    /** Se va de su llamada, por lo que sea. @param dicho lo que leen los demás */
    public void sacar(UUID quien, String dicho) {
        Llamada suya = enLlamada.remove(quien);
        if (suya == null) {
            return;
        }
        suya.personas.remove(quien);
        linea.estado(quien, suya, Fase.TERMINO, "");
        if (suya.sigue()) {
            contar(suya, dicho);
            return;
        }
        for (UUID otro : List.copyOf(suya.personas.keySet())) {
            boolean habia = suya.personas.get(otro).entro;
            suya.personas.remove(otro);
            enLlamada.remove(otro);
            linea.estado(otro, suya, Fase.TERMINO, habia ? dicho : "Llamada perdida");
        }
    }

    /** @param conVideo cuántas llamadas pueden tener video real a la vez */
    public void poner(UUID quien, boolean microfono, Video video, String filtro, int conVideo) {
        Llamada suya = enLlamada.get(quien);
        if (suya == null) {
            return;
        }
        Llamada.Persona persona = suya.una(quien);
        boolean cabe = video != Video.REAL || suya.conVideoReal() || todas().stream().filter(Llamada::conVideoReal).count() < conVideo;
        persona.microfono = microfono;
        persona.video = cabe ? video : Video.LIGERO;
        persona.filtro = filtro;
        contar(suya, "");
        if (!cabe) {
            linea.estado(quien, suya, suya.fase(quien), "Ya no cabe otra llamada con video real. La tuya va en ligero");
        }
    }

    /** Las que nadie contestó se pierden. */
    public void tick(long ahora) {
        for (Llamada llamada : todas()) {
            Map<UUID, String> tarde = llamada.personas.values().stream().filter(una -> !una.entro && ahora - una.desde > SUENA)
                    .collect(Collectors.toMap(una -> una.quien, una -> una.nombre));
            tarde.forEach((quien, nombre) -> sacar(quien, nombre + " no contestó"));
        }
    }
}
