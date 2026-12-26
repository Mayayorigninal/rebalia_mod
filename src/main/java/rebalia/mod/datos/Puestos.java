package rebalia.mod.datos;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/** Reparte a quienes comparten un punto con radio, para que no se paren unos encima de otros. */
public final class Puestos {
    private static final double ANGULO_DE_GIRASOL = Math.PI * (3 - Math.sqrt(5));

    private final Map<String, Punto> porNpc;

    Puestos(Map<String, Punto> porNpc) {
        this.porNpc = porNpc;
    }

    static Puestos repartir(Caminos caminos, Collection<Ficha> fichas) {
        Map<String, TreeSet<String>> visitas = new HashMap<>();
        for (Ficha ficha : fichas) {
            ficha.todosLosPasos().flatMap(paso -> paso.puntos().stream())
                    .forEach(punto -> visitas.computeIfAbsent(punto, p -> new TreeSet<>()).add(ficha.id()));
        }
        Map<String, Punto> porNpc = new HashMap<>();
        visitas.forEach((nombre, npcs) -> {
            Punto punto = caminos.punto(nombre);
            if (punto.radio() > 0) {
                List<String> orden = new ArrayList<>(npcs);
                for (int i = 0; i < orden.size(); i++) {
                    porNpc.put(clave(orden.get(i), nombre), girasol(punto, i, orden.size()));
                }
            }
        });
        return new Puestos(porNpc);
    }

    /** Las semillas de un girasol: llenan un círculo dejando a todas casi la misma distancia. */
    private static Punto girasol(Punto centro, int numero, int cantidad) {
        double distancia = centro.radio() * Math.sqrt((numero + 0.5) / cantidad);
        double angulo = numero * ANGULO_DE_GIRASOL;
        double dx = Math.cos(angulo) * distancia;
        double dz = Math.sin(angulo) * distancia;
        // Quien no tiene una dirección marcada mira hacia el centro, como en una plática.
        float mira = Float.isNaN(centro.mira()) ? Ruta.giro(-dx, -dz) : centro.mira();
        return new Punto(centro.nombre(), centro.mundo(), centro.x() + dx, centro.y(), centro.z() + dz, mira, 0, false,
                centro.techo(), centro.seLlama());
    }

    /** Dónde se para ese NPC cuando va a ese punto. */
    public Punto de(String npc, Punto punto) {
        return punto.radio() > 0 ? porNpc.getOrDefault(clave(npc, punto.nombre()), punto) : punto;
    }

    private static String clave(String npc, String punto) {
        return npc + "@" + punto;
    }
}
