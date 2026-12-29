package rebalia.mod.dialogo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import rebalia.mod.dialogo.condiciones.DeLaPlatica;

/**
 * Le agrega a un diálogo propio la pregunta «¿Cómo estás?», que lleva al diálogo que tienen todos los que sienten. Así no hay
 * que escribirla en cada NPC. También la lleva quien empieza con una frase sin nada que contestar: si no, la charla
 * terminaría ahí, sin el menú de acciones, y parecería que ya no quiere hablar.
 */
public final class Injerto {
    /** La parte del diálogo de todos a la que se llega preguntando. */
    static final String PARTE = "como_estas";
    /** Con lo que empieza quien tiene algo pendiente con el jugador. */
    static final String PENDIENTE = "lo_que_paso";
    private static final String PREGUNTA = "¿Cómo estás?";
    /** Con esto empiezan los nombres de las partes injertadas, para que no choquen con las del diálogo propio. */
    private static final String PREFIJO = "mente:";
    private static final String DESPEDIDA = "Hasta luego.";
    private static final int CABEN = 9;

    private Injerto() {
    }

    /** @return el mismo diálogo si no hay dónde poner la pregunta */
    public static Dialogo en(Dialogo propio, Dialogo deTodos) {
        Map<String, Dialogo.Parte> partes = new LinkedHashMap<>(propio.partes());
        boolean cabe = false;
        for (Dialogo.Regla regla : propio.entrada()) {
            Dialogo.Parte parte = propio.partes().get(regla.irA());
            // Donde solo se puede seguir, o a un dormido, no hay nada que preguntar.
            if (parte != null && !regla.si().esParaDormidos() && parte.opciones().size() < CABEN
                    && (parte.opciones().isEmpty() || parte.opciones().stream().anyMatch(una -> !una.texto().isEmpty()))) {
                partes.put(parte.nombre(), con(parte));
                cabe = true;
            }
        }
        if (!cabe || !deTodos.partes().containsKey(PARTE)) {
            return propio;
        }
        deTodos.partes().values().forEach(una -> partes.put(PREFIJO + una.nombre(), mover(una)));
        List<Dialogo.Regla> entrada = new ArrayList<>(propio.entrada());
        if (deTodos.partes().containsKey(PENDIENTE)) {
            // Primero lo que se deben, y después lo que tenga que decir. Se habla una sola vez.
            entrada.addFirst(new Dialogo.Regla(new DeLaPlatica("tema", List.of("pendiente")), PREFIJO + PENDIENTE));
        }
        return new Dialogo(propio.id(), propio.archivo(), propio.enChat(), List.copyOf(entrada), partes, propio.menciones());
    }

    /** Al final, o antes de la última opción si es para despedirse. */
    private static Dialogo.Parte con(Dialogo.Parte parte) {
        List<Dialogo.Opcion> opciones = new ArrayList<>(parte.opciones());
        if (opciones.isEmpty()) {
            opciones.add(new Dialogo.Opcion(DESPEDIDA, Condicion.SIEMPRE, null, List.of(), null));
        }
        opciones.add(opciones.getLast().irA() == null ? opciones.size() - 1 : opciones.size(), new Dialogo.Opcion(PREGUNTA, Condicion.SIEMPRE, null, List.of(), PREFIJO + PARTE));
        return new Dialogo.Parte(parte.nombre(), parte.lineas(), parte.alEntrar(), List.copyOf(opciones));
    }

    private static Dialogo.Parte mover(Dialogo.Parte parte) {
        return new Dialogo.Parte(PREFIJO + parte.nombre(), parte.lineas(), parte.alEntrar(), parte.opciones().stream()
                .map(una -> una.irA() == null || una.irA().equals(Dialogo.INICIO) ? una
                        : new Dialogo.Opcion(una.texto(), una.si(), una.motivo(), una.hacer(), PREFIJO + una.irA())).toList());
    }
}
