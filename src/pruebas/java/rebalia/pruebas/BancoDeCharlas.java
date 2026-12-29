package rebalia.pruebas;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import rebalia.mod.RebaliaMod;
import rebalia.mod.charla.Red;
import rebalia.mod.poblacion.Vecino;

/** Le habla varias veces a cada NPC que tenga cuerpo, contestando y yéndose de todas las formas, y cuenta cuándo no se pudo. */
final class BancoDeCharlas {
    private static final int VECES = 8;

    private final Random azar = new Random(5);
    private final Map<String, Integer> cuentas = new TreeMap<>();
    private final List<Vecino> faltan = new ArrayList<>(RebaliaMod.poblacion().vecinos());
    private int veces;

    /** Una charla por tick. Devuelve false al terminar. */
    boolean tick(JugadorFalso jugador) {
        if (faltan.isEmpty()) {
            return false;
        }
        Vecino vecino = faltan.getFirst();
        if (vecino.cuerpo() == null || ++veces > VECES) {
            cuentas.merge(vecino.cuerpo() == null ? "sin cuerpo" : "vecinos", 1, Integer::sum);
            faltan.removeFirst();
            veces = 0;
            return true;
        }
        var cuerpo = vecino.cuerpo();
        jugador.mensajes.clear();
        jugador.ventana = null;
        jugador.llevar(cuerpo.getX() + 1, cuerpo.getY(), cuerpo.getZ());
        jugador.hablarCon(cuerpo);
        String vez = veces == 1 ? "la primera vez" : "después";
        if (jugador.ventana == null) {
            anotar("sin ventana " + vez + " " + cuerpo.actividad().nombre() + " " + jugador.mensajes.stream()
                    .map(uno -> uno.replace(vecino.ficha().nombre(), "X")).toList());
            return true;
        }
        if (jugador.ventana.opciones().isEmpty()) {
            anotar("sin nada que contestar " + vez + " " + cuerpo.actividad().nombre() + " " + vecino.ficha().dialogo().id());
        }
        for (int i = 0; i < 6 && jugador.ventana != null; i++) {
            List<Integer> puede = new ArrayList<>();
            jugador.ventana.opciones().stream().filter(una -> una.motivo().isEmpty()).forEach(una -> puede.add(una.numero()));
            jugador.ventana.acciones().stream().filter(una -> una.motivo().isEmpty()).forEach(una -> puede.add(una.numero()));
            int cual = azar.nextInt(puede.size() + 1);
            if (cual == puede.size()) {
                break;
            }
            jugador.contestar(puede.get(cual));
        }
        // A veces la cierra y a veces la deja abierta y le vuelve a hablar.
        if (jugador.ventana != null && azar.nextBoolean()) {
            jugador.contestar(Red.CERRAR);
        }
        anotar("bien");
        return true;
    }

    private void anotar(String que) {
        cuentas.merge(que, 1, Integer::sum);
    }

    String resumen() {
        return "CHARLAS " + cuentas;
    }
}
