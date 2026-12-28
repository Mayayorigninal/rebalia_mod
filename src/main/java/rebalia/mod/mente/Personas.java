package rebalia.mod.mente;

import java.util.UUID;

/**
 * Cómo se reconoce a una persona. Un NPC es su id y, si ya hubo un reemplazo, su número: «panadera~1» es la segunda persona
 * que ocupa ese lugar, y no hereda amigos ni rencores. Un jugador es «@» y su UUID.
 */
public final class Personas {
    private static final char RELEVO = '~';

    private Personas() {
    }

    public static String npc(String id, int relevo) {
        return relevo == 0 ? id : id + RELEVO + relevo;
    }

    public static String jugador(UUID uuid) {
        return "@" + uuid;
    }

    public static boolean esJugador(String persona) {
        return persona.charAt(0) == '@';
    }

    /** El id de su archivo, sin importar quién lo ocupe. */
    public static String id(String persona) {
        int corte = persona.indexOf(RELEVO);
        return corte < 0 ? persona : persona.substring(0, corte);
    }
}
