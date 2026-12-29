package rebalia.mod.social;

import java.util.UUID;

/**
 * Quién escribe en la red social.
 *
 * @param quien  «@uuid» si es un jugador, o quién es en el pueblo, como en la mente de los vecinos: «panadera~1»
 * @param nombre como se llamaba al escribirlo
 */
public record Autor(String quien, String nombre) {
    public static String jugador(UUID uuid) {
        return "@" + uuid;
    }

    public boolean esVecino() {
        return !quien.startsWith("@");
    }

    /** Null si es un vecino. */
    public UUID uuid() {
        return esVecino() ? null : UUID.fromString(quien.substring(1));
    }
}
