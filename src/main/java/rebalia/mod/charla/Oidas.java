package rebalia.mod.charla;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import net.minecraft.server.level.ServerPlayer;
import rebalia.mod.RebaliaMod;
import rebalia.mod.dialogo.Correcciones;
import rebalia.mod.dialogo.Historial;
import rebalia.mod.dialogo.Motivo;
import rebalia.mod.dialogo.NotaDeFrase;
import rebalia.mod.dialogo.Parte;
import rebalia.mod.dialogo.Situacion;
import rebalia.mod.dialogo.Trozo;
import rebalia.mod.editor.Editores;

/** Lo último que leyó cada jugador que puede corregir frases, para que diga «esa». De los demás no se anota nada. */
public final class Oidas {
    /** Una charla larga con varias piezas por respuesta cabe completa. */
    private static final int CUANTAS = 60;
    /** En {@link Frase#turno}: la dijo alguien sin que le hablaran. */
    public static final int AL_AIRE = -1;
    /** En {@link Frase#turno}: la está leyendo en su historial. */
    public static final int HISTORIAL = -2;

    /**
     * Algo que alguien dijo, armado con uno o más trozos.
     *
     * @param turno el de la charla, o {@link #AL_AIRE}
     * @param lugar su lugar entre las frases de ese turno
     */
    private record Frase(String quien, int turno, int lugar, List<Trozo> trozos, Situacion situacion) {
    }

    /** Un trozo de esa frase, con el número con el que se pide corregirlo. */
    public static final class Oida {
        final int numero;
        private final Frase frase;
        private final int cual;
        private final String id = "n" + Long.toString(System.currentTimeMillis(), 36);
        private List<Motivo> motivos = List.of();
        private String nota = "";

        private Oida(int numero, Frase frase, int cual) {
            this.numero = numero;
            this.frase = frase;
            this.cual = cual;
        }

        public int numero() {
            return numero;
        }

        public String quien() {
            return frase.quien;
        }

        public int turno() {
            return frase.turno;
        }

        public int lugar() {
            return frase.lugar;
        }

        public Trozo trozo() {
            return frase.trozos.get(cual);
        }

        /** Lo que ya se opinó de ella. */
        public List<Motivo> motivos() {
            return motivos;
        }

        public String nota() {
            return nota;
        }

        public void opinar(NotaDeFrase una) {
            motivos = una.motivos();
            nota = una.nota();
        }

        public NotaDeFrase anotar(List<Motivo> porQue, String texto, String quien) {
            Trozo suyo = trozo();
            return new NotaDeFrase(id + "_" + numero, suyo.origen(), frase.quien, suyo.original(), suyo.dicho(),
                    suyo.texto().equals(suyo.original()) ? null : suyo.texto(), suyo.marcado(), porQue, texto, frase.situacion, quien);
        }

        /** Lo que se leería ahora en lugar de toda la frase. */
        public List<Parte> entera() {
            return Trozo.partes(frase.trozos);
        }
    }

    private final Map<UUID, Deque<Oida>> porJugador = new HashMap<>();
    /** Lo que tiene abierto de su historial. */
    private final Map<UUID, List<Oida>> leyendo = new HashMap<>();
    private int ultimo;

    /** @return lo que se anotó, o vacía si ese jugador no puede corregir */
    List<Oida> oir(ServerPlayer jugador, String quien, int turno, int lugar, List<Trozo> trozos, Situacion situacion) {
        if (trozos.isEmpty() || !Editores.puede(jugador)) {
            return List.of();
        }
        Deque<Oida> suyas = porJugador.computeIfAbsent(jugador.getUUID(), nuevo -> new ArrayDeque<>());
        List<Oida> nuevas = numerar(new Frase(quien, turno, lugar, new ArrayList<>(trozos), situacion));
        suyas.addAll(nuevas);
        while (suyas.size() > CUANTAS) {
            suyas.removeFirst();
        }
        return nuevas;
    }

    /**
     * Las de su historial, para que también se puedan corregir. Reemplazan a las del que hubiera abierto antes.
     *
     * @return las de cada línea, o vacía si ese jugador no puede corregir
     */
    List<List<Oida>> leer(ServerPlayer jugador, List<Historial.Linea> lineas) {
        leyendo.remove(jugador.getUUID());
        if (!Editores.puede(jugador)) {
            return List.of();
        }
        Correcciones correcciones = RebaliaMod.poblacion().datos().reglas().correcciones();
        List<List<Oida>> todas = new ArrayList<>();
        for (Historial.Linea una : lineas) {
            // Ya no se sabe con qué se llenaron sus huecos.
            todas.add(numerar(new Frase(una.quien(), HISTORIAL, todas.size(), new ArrayList<>(una.escritas().stream().map(escrita ->
                    correcciones.trozo(escrita.origen(), escrita.texto(), UnaryOperator.identity())).toList()),
                    Situacion.de(lineas, todas.size()))));
        }
        leyendo.put(jugador.getUUID(), todas.stream().flatMap(List::stream).toList());
        return todas;
    }

    private List<Oida> numerar(Frase frase) {
        List<Oida> nuevas = new ArrayList<>();
        for (int i = 0; i < frase.trozos.size(); i++) {
            nuevas.add(new Oida(++ultimo, frase, i));
        }
        return nuevas;
    }

    /** De la más nueva a la más vieja. */
    public List<Oida> de(ServerPlayer jugador, int cuantas) {
        List<Oida> todas = new ArrayList<>();
        Deque<Oida> suyas = porJugador.getOrDefault(jugador.getUUID(), new ArrayDeque<>());
        for (Iterator<Oida> una = suyas.descendingIterator(); una.hasNext() && todas.size() < cuantas; ) {
            todas.add(una.next());
        }
        return todas;
    }

    /** Null si ya pasó mucho desde que la leyó. */
    public Oida buscar(ServerPlayer jugador, int numero) {
        return Stream.concat(porJugador.getOrDefault(jugador.getUUID(), new ArrayDeque<>()).stream(),
                leyendo.getOrDefault(jugador.getUUID(), List.of()).stream()).filter(una -> una.numero == numero).findFirst().orElse(null);
    }

    /** Pone en lo ya leído lo que ahora dice cada frase. */
    public void corregir(Correcciones correcciones) {
        Stream.concat(porJugador.values().stream().flatMap(Deque::stream), leyendo.values().stream().flatMap(List::stream))
                .map(una -> una.frase).distinct().forEach(frase -> frase.trozos.replaceAll(trozo -> trozo.con(correcciones)));
    }

    public void olvidar(ServerPlayer jugador) {
        porJugador.remove(jugador.getUUID());
        leyendo.remove(jugador.getUUID());
    }
}
