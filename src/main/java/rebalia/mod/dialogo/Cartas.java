package rebalia.mod.dialogo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Las cartas de un jugador, también las que vienen en camino. */
public final class Cartas {
    /** Al pasar de aquí se tira la más vieja que ya leyó. */
    public static final int MAXIMO = 60;

    /**
     * @param numero  la distingue de las demás de este jugador
     * @param carta   el nombre de su archivo en cartas/. El texto se lee de ahí cada vez, así que se puede corregir
     * @param npc     el id de quien la mandó, o "" si fue un comando
     * @param dias    cuántos días del juego tarda en llegar
     * @param avisada si ya se le dijo que llegó
     */
    public record Sobre(int numero, String carta, String npc, int dias, Instante enviada, boolean avisada, boolean leida) {
        public boolean llego(Instante ahora) {
            return new Espera(dias, Espera.Unidad.DIAS).yaPaso(enviada, ahora);
        }

        Sobre ya(boolean avisada, boolean leida) {
            return new Sobre(numero, carta, npc, dias, enviada, avisada, leida);
        }
    }

    private final List<Sobre> todas;

    public Cartas() {
        this(List.of());
    }

    public Cartas(List<Sobre> guardadas) {
        todas = new ArrayList<>(guardadas);
    }

    public List<Sobre> todas() {
        return List.copyOf(todas);
    }

    /** Devuelve false si ya tiene esa misma, del mismo NPC, sin leer: dos veces no diría nada nuevo. */
    public boolean enviar(String carta, String npc, int dias, Instante ahora) {
        if (todas.stream().anyMatch(una -> una.carta().equals(carta) && una.npc().equals(npc) && !una.leida())) {
            return false;
        }
        if (todas.size() >= MAXIMO) {
            todas.remove(todas.stream().filter(Sobre::leida).findFirst().orElse(todas.getFirst()));
        }
        int numero = todas.stream().mapToInt(Sobre::numero).max().orElse(0) + 1;
        todas.add(new Sobre(numero, carta, npc, dias, ahora, false, false));
        return true;
    }

    /** Las que ya llegaron, primero la última que salió. */
    public List<Sobre> llegaron(Instante ahora) {
        return todas.stream().filter(una -> una.llego(ahora)).sorted(Comparator.comparingInt(Sobre::numero).reversed()).toList();
    }

    /** Null si no la tiene o todavía no llega. */
    public Sobre buscar(int numero, Instante ahora) {
        return todas.stream().filter(una -> una.numero() == numero && una.llego(ahora)).findFirst().orElse(null);
    }

    public void yaSeAviso(Sobre cual) {
        cambiar(cual.numero(), cual.ya(true, cual.leida()));
    }

    public void yaSeLeyo(Sobre cual) {
        cambiar(cual.numero(), cual.ya(true, true));
    }

    public void tirar(Sobre cual) {
        todas.removeIf(una -> una.numero() == cual.numero());
    }

    private void cambiar(int numero, Sobre nuevo) {
        todas.replaceAll(una -> una.numero() == numero ? nuevo : una);
    }
}
