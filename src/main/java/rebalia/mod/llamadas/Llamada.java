package rebalia.mod.llamadas;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Una llamada y quienes están en ella o les está sonando. La cambia {@link Centralita}. */
public final class Llamada {
    /** Alguien en la llamada. */
    public static final class Persona {
        final UUID quien;
        final String nombre;
        final long desde;
        boolean entro;
        boolean microfono = true;
        Video video = Video.APAGADO;
        String filtro = "";

        Persona(UUID quien, String nombre, boolean entro, long desde) {
            this.quien = quien;
            this.nombre = nombre;
            this.entro = entro;
            this.desde = desde;
        }

        public UUID quien() {
            return quien;
        }

        public String nombre() {
            return nombre;
        }

        /** False si todavía le está sonando. */
        public boolean entro() {
            return entro;
        }

        public boolean microfono() {
            return microfono;
        }

        public Video video() {
            return video;
        }

        public String filtro() {
            return filtro;
        }
    }

    private final int id;
    final Map<UUID, Persona> personas = new LinkedHashMap<>();
    /** Cuándo contestó el primero, o -1. */
    long empezo = -1;

    Llamada(int id) {
        this.id = id;
    }

    public int id() {
        return id;
    }

    /** Todos, y él primero. */
    public List<Persona> desde(UUID quien) {
        List<Persona> todos = new ArrayList<>(personas.values());
        todos.sort((uno, otro) -> Boolean.compare(otro.quien.equals(quien), uno.quien.equals(quien)));
        return todos;
    }

    public Persona una(UUID quien) {
        return personas.get(quien);
    }

    public int segundos(long ahora) {
        return empezo < 0 ? 0 : (int) ((ahora - empezo) / 1000);
    }

    public Fase fase(UUID quien) {
        Persona suya = personas.get(quien);
        return suya == null ? Fase.TERMINO : !suya.entro ? Fase.ENTRA : adentro() > 1 ? Fase.EN_LLAMADA : Fase.SUENA;
    }

    long adentro() {
        return personas.values().stream().filter(una -> una.entro).count();
    }

    boolean conVideoReal() {
        return personas.values().stream().anyMatch(una -> una.video == Video.REAL);
    }

    /** Sigue si hay dos hablando, o uno esperando a que le contesten. */
    boolean sigue() {
        long adentro = adentro();
        return adentro > 1 || adentro == 1 && personas.size() > 1;
    }
}
