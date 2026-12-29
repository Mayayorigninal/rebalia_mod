package rebalia.mod.social;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/** Lo que se ha publicado, de lo más nuevo a lo más viejo, con sus reacciones y comentarios. */
public final class Muro {
    /** Los más viejos se van, para que una publicación famosa no crezca sin fin. */
    static final int COMENTARIOS = 100;

    public record Comentario(int id, Autor autor, String texto, long cuando) {
    }

    /** Una publicación. */
    public static final class Entrada {
        private final int id;
        private final Autor autor;
        private final String texto;
        private final long cuando;
        private final Adjunto adjunto;
        private final Map<String, Integer> reacciones;
        private final List<Comentario> comentarios;
        private int siguiente;
        /** A quiénes ya se les avisó que reaccionaron: poner y quitar muchas veces no molesta al autor. No se guarda. */
        private final Set<String> avisados = new HashSet<>();

        public Entrada(int id, Autor autor, String texto, long cuando, Adjunto adjunto, Map<String, Integer> reacciones,
                List<Comentario> comentarios, int siguiente) {
            this.id = id;
            this.autor = autor;
            this.texto = texto;
            this.cuando = cuando;
            this.adjunto = adjunto;
            this.reacciones = new HashMap<>(reacciones);
            this.comentarios = new ArrayList<>(comentarios);
            this.siguiente = siguiente;
            avisados.addAll(reacciones.keySet());
        }

        public int id() {
            return id;
        }

        public Autor autor() {
            return autor;
        }

        public String texto() {
            return texto;
        }

        /** En milisegundos de verdad. */
        public long cuando() {
            return cuando;
        }

        public Adjunto adjunto() {
            return adjunto;
        }

        public Map<String, Integer> reacciones() {
            return Map.copyOf(reacciones);
        }

        /** Del más viejo al más nuevo. */
        public List<Comentario> comentarios() {
            return List.copyOf(comentarios);
        }

        public int siguiente() {
            return siguiente;
        }

        /** @param cual negativo para quitarla. @return si hay que avisarle al autor */
        public boolean reaccionar(String quien, int cual) {
            if (cual < 0) {
                reacciones.remove(quien);
                return false;
            }
            reacciones.put(quien, cual);
            return !quien.equals(autor.quien()) && avisados.add(quien);
        }

        public void comentar(Autor quien, String dice, long cuando) {
            comentarios.add(new Comentario(siguiente++, quien, dice, cuando));
            if (comentarios.size() > COMENTARIOS) {
                comentarios.removeFirst();
            }
        }

        /** @return false si ya no estaba */
        public boolean quitarComentario(int cual) {
            return comentarios.removeIf(uno -> uno.id == cual);
        }

        public long cuantosComentan(boolean vecinos) {
            return comentarios.stream().filter(uno -> uno.autor.esVecino() == vecinos).count();
        }
    }

    private final List<Entrada> entradas;
    private int siguiente;

    public Muro() {
        this(List.of(), 1);
    }

    public Muro(List<Entrada> entradas, int siguiente) {
        this.entradas = new ArrayList<>(entradas);
        this.siguiente = siguiente;
    }

    public List<Entrada> todas() {
        return List.copyOf(entradas);
    }

    public int siguiente() {
        return siguiente;
    }

    /** Null si ya no existe. */
    public Entrada una(int id) {
        return entradas.stream().filter(entrada -> entrada.id == id).findFirst().orElse(null);
    }

    public Entrada publicar(Autor autor, String texto, Adjunto adjunto, long cuando) {
        var nueva = new Entrada(siguiente++, autor, texto, cuando, adjunto, Map.of(), List.of(), 1);
        entradas.addFirst(nueva);
        return nueva;
    }

    public void borrar(int id) {
        entradas.removeIf(entrada -> entrada.id == id);
    }

    /**
     * Las que siguen, en orden.
     *
     * @param antesDe la última que ya se vio, o 0
     */
    public List<Entrada> hoja(int antesDe, Predicate<Autor> quienes, int cuantas) {
        return entradas.stream().filter(entrada -> (antesDe <= 0 || entrada.id < antesDe) && quienes.test(entrada.autor)).limit(cuantas).toList();
    }

    /**
     * Quita las más viejas hasta que quepan. Las de vecinos se cuentan aparte: por mucho que publiquen, no empujan a las de
     * jugadores.
     *
     * @return las que se fueron, para borrar sus fotos
     */
    public List<Entrada> recortar(int maximo, long bytes) {
        List<Entrada> fuera = new ArrayList<>();
        long peso = 0;
        int deJugadores = 0;
        int deVecinos = 0;
        for (Entrada entrada : entradas) {
            peso += entrada.adjunto.peso();
            int van = entrada.autor.esVecino() ? ++deVecinos : ++deJugadores;
            if (van > maximo || peso > bytes) {
                fuera.add(entrada);
                peso -= entrada.adjunto.peso();
            }
        }
        entradas.removeAll(fuera);
        return fuera;
    }
}
