package rebalia.mod.dialogo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Le agrega a un diálogo propio la pregunta «¿Cómo estás?», que lleva al diálogo que tienen todos los que sienten. Así no hay
 * que escribirla en cada NPC.
 */
public final class Injerto {
    /** La parte del diálogo de todos a la que se llega preguntando. */
    static final String PARTE = "como_estas";
    private static final String PREGUNTA = "¿Cómo estás?";
    /** Con esto empiezan los nombres de las partes injertadas, para que no choquen con las del diálogo propio. */
    private static final String PREFIJO = "mente:";
    private static final int CABEN = 9;

    private Injerto() {
    }

    /** @return el mismo diálogo si no hay dónde poner la pregunta */
    public static Dialogo en(Dialogo propio, Dialogo deTodos) {
        Map<String, Dialogo.Parte> partes = new LinkedHashMap<>(propio.partes());
        boolean cabe = false;
        for (Dialogo.Regla regla : propio.entrada()) {
            Dialogo.Parte parte = propio.partes().get(regla.irA());
            // Donde solo se puede seguir, no hay nada que preguntar.
            if (parte != null && parte.opciones().size() < CABEN && parte.opciones().stream().anyMatch(una -> !una.texto().isEmpty())) {
                partes.put(parte.nombre(), con(parte));
                cabe = true;
            }
        }
        if (!cabe || !deTodos.partes().containsKey(PARTE)) {
            return propio;
        }
        deTodos.partes().values().forEach(una -> partes.put(PREFIJO + una.nombre(), mover(una)));
        return new Dialogo(propio.id(), propio.archivo(), propio.enChat(), propio.entrada(), partes, propio.menciones());
    }

    /** Al final, o antes de la última opción si es para despedirse. */
    private static Dialogo.Parte con(Dialogo.Parte parte) {
        List<Dialogo.Opcion> opciones = new ArrayList<>(parte.opciones());
        opciones.add(opciones.getLast().irA() == null ? opciones.size() - 1 : opciones.size(), new Dialogo.Opcion(PREGUNTA, Condicion.SIEMPRE, null, List.of(), PREFIJO + PARTE));
        return new Dialogo.Parte(parte.nombre(), parte.lineas(), parte.alEntrar(), List.copyOf(opciones));
    }

    private static Dialogo.Parte mover(Dialogo.Parte parte) {
        return new Dialogo.Parte(PREFIJO + parte.nombre(), parte.lineas(), parte.alEntrar(), parte.opciones().stream()
                .map(una -> una.irA() == null || una.irA().equals(Dialogo.INICIO) ? una
                        : new Dialogo.Opcion(una.texto(), una.si(), una.motivo(), una.hacer(), PREFIJO + una.irA())).toList());
    }
}
