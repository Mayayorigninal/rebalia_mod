package rebalia.mod.social;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Lo que se han escrito los jugadores entre sí. */
public final class Conversaciones {
    /** De cada plática solo se guardan los últimos. */
    static final int MENSAJES = 100;

    /** @param cuando en milisegundos de verdad */
    public record Mensaje(UUID de, String texto, long cuando, Adjunto adjunto) {
    }

    /** La plática entre dos. */
    public static final class Platica {
        private final List<Mensaje> mensajes;
        private final Map<UUID, Integer> sinLeer;

        public Platica(List<Mensaje> mensajes, Map<UUID, Integer> sinLeer) {
            this.mensajes = new ArrayList<>(mensajes);
            this.sinLeer = new HashMap<>(sinLeer);
        }

        /** Del más viejo al más nuevo. */
        public List<Mensaje> mensajes() {
            return List.copyOf(mensajes);
        }

        public Map<UUID, Integer> sinLeer() {
            return Map.copyOf(sinLeer);
        }

        public int sinLeer(UUID quien) {
            return sinLeer.getOrDefault(quien, 0);
        }
    }

    private final Map<String, Platica> todas;

    public Conversaciones(Map<String, Platica> todas) {
        this.todas = new HashMap<>(todas);
    }

    public Map<String, Platica> todas() {
        return Map.copyOf(todas);
    }

    private static String entre(UUID uno, UUID otro) {
        return uno.compareTo(otro) < 0 ? uno + " " + otro : otro + " " + uno;
    }

    /** Null si nunca se han escrito. */
    public Platica una(UUID uno, UUID otro) {
        return todas.get(entre(uno, otro));
    }

    /** @return el que ya no cupo, para borrar su foto, o null */
    public Mensaje escribir(UUID de, UUID para, String texto, Adjunto adjunto, long cuando) {
        Platica platica = todas.computeIfAbsent(entre(de, para), nueva -> new Platica(List.of(), Map.of()));
        platica.mensajes.add(new Mensaje(de, texto, cuando, adjunto));
        platica.sinLeer.merge(para, 1, Integer::sum);
        return platica.mensajes.size() > MENSAJES ? platica.mensajes.removeFirst() : null;
    }

    /** @return si había algo sin leer */
    public boolean leer(UUID quien, UUID con) {
        Platica platica = una(quien, con);
        return platica != null && platica.sinLeer.remove(quien) != null;
    }

    public int sinLeer(UUID quien) {
        return todas.values().stream().mapToInt(platica -> platica.sinLeer(quien)).sum();
    }

    /** Si esa foto se la mandaron a él o la mandó él. */
    public boolean puedeVer(UUID quien, int album) {
        String suyo = quien.toString();
        return todas.entrySet().stream().filter(una -> una.getKey().contains(suyo))
                .anyMatch(una -> una.getValue().mensajes.stream().anyMatch(mensaje -> mensaje.adjunto.album() == album));
    }

    /** Si entre todas pesan de más, las fotos más viejas se pierden, pero no lo que se escribió. @return las que hay que borrar */
    public List<Integer> recortar(long bytes) {
        record Lugar(Platica platica, int cual, Mensaje mensaje) {
        }
        List<Lugar> conFoto = new ArrayList<>();
        for (Platica platica : todas.values()) {
            for (int i = 0; i < platica.mensajes.size(); i++) {
                if (platica.mensajes.get(i).adjunto.hay()) {
                    conFoto.add(new Lugar(platica, i, platica.mensajes.get(i)));
                }
            }
        }
        conFoto.sort((uno, otro) -> Long.compare(otro.mensaje.cuando, uno.mensaje.cuando));
        List<Integer> fuera = new ArrayList<>();
        long peso = 0;
        for (Lugar lugar : conFoto) {
            Mensaje antes = lugar.mensaje;
            peso += antes.adjunto.peso();
            if (peso > bytes) {
                fuera.add(antes.adjunto.album());
                lugar.platica.mensajes.set(lugar.cual, new Mensaje(antes.de,
                        antes.texto.isEmpty() ? "(Esta foto ya no está)" : antes.texto, antes.cuando, Adjunto.NINGUNO));
            }
        }
        return fuera;
    }
}
