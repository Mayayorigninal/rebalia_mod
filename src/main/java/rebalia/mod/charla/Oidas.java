package rebalia.mod.charla;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import rebalia.mod.dialogo.Correcciones;
import rebalia.mod.dialogo.Trozo;
import rebalia.mod.editor.Editores;

/** Lo último que leyó cada jugador que puede corregir frases, para que diga «esa». De los demás no se anota nada. */
public final class Oidas {
    /** Una charla larga con varias piezas por respuesta cabe completa. */
    private static final int CUANTAS = 60;
    /** En {@link Frase#turno}: la dijo alguien sin que le hablaran. */
    public static final int AL_AIRE = -1;

    /**
     * Algo que alguien dijo, armado con uno o más trozos.
     *
     * @param turno el de la charla, o {@link #AL_AIRE}
     * @param lugar su lugar entre las frases de ese turno
     */
    private record Frase(String quien, int turno, int lugar, List<Trozo> trozos) {
    }

    /** Un trozo de esa frase, con el número con el que se pide corregirlo. */
    public static final class Oida {
        final int numero;
        private final Frase frase;
        private final int cual;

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

        /** Lo que se leería ahora en lugar de toda la frase. */
        public String entera() {
            return Trozo.juntar(frase.trozos);
        }
    }

    private final Map<UUID, Deque<Oida>> porJugador = new HashMap<>();
    private int ultimo;

    /** @return lo que se anotó, o vacía si ese jugador no puede corregir */
    List<Oida> oir(ServerPlayer jugador, String quien, int turno, int lugar, List<Trozo> trozos) {
        if (trozos.isEmpty() || !Editores.puede(jugador)) {
            return List.of();
        }
        Deque<Oida> suyas = porJugador.computeIfAbsent(jugador.getUUID(), nuevo -> new ArrayDeque<>());
        var frase = new Frase(quien, turno, lugar, new ArrayList<>(trozos));
        List<Oida> nuevas = new ArrayList<>();
        for (int i = 0; i < trozos.size(); i++) {
            nuevas.add(new Oida(++ultimo, frase, i));
        }
        suyas.addAll(nuevas);
        while (suyas.size() > CUANTAS) {
            suyas.removeFirst();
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
        return porJugador.getOrDefault(jugador.getUUID(), new ArrayDeque<>()).stream().filter(una -> una.numero == numero).findFirst().orElse(null);
    }

    /** Pone en lo ya leído lo que ahora dice cada frase. */
    public void corregir(Correcciones correcciones) {
        porJugador.values().forEach(suyas -> suyas.forEach(una -> una.frase.trozos.replaceAll(trozo -> trozo.con(correcciones))));
    }

    public void olvidar(ServerPlayer jugador) {
        porJugador.remove(jugador.getUUID());
    }
}
