package rebalia.voz;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Alguien en una llamada y dónde está.
 *
 * @param habla el número de su llamada, o 0 si apagó su micrófono
 * @param oye   el número de su llamada
 */
record EnLlamada(int habla, int oye, Object mundo, double x, double y, double z) {
    /** @param cerca hasta cuántos bloques ya se oyen bien sin teléfono */
    private boolean estaJuntoA(EnLlamada otro, double cerca) {
        double dx = x - otro.x;
        double dy = y - otro.y;
        double dz = z - otro.z;
        return mundo.equals(otro.mundo) && dx * dx + dy * dy + dz * dz < cerca * cerca;
    }

    /** A quiénes les debe llegar por teléfono lo que dice. */
    static List<UUID> quienesOyen(Map<UUID, EnLlamada> todos, UUID quien, double cerca) {
        EnLlamada suya = todos.get(quien);
        return suya == null || suya.habla == 0 ? List.of() : todos.entrySet().stream()
                .filter(una -> !una.getKey().equals(quien) && una.getValue().oye == suya.habla && !una.getValue().estaJuntoA(suya, cerca))
                .map(Map.Entry::getKey).toList();
    }
}
