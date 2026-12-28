package rebalia.mod.caminos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import rebalia.mod.caminos.Trazo.Huella;
import rebalia.mod.datos.Punto;

/**
 * Une una calle recién caminada con las que ya estaban: donde las cruza y donde empieza o termina a media calle.
 * Así nadie tiene que acordarse de marcar un punto en cada cruce.
 */
final class Enlaces {
    /** Si ya hay un punto a menos de esto del cruce, se usa ese. */
    private static final double YA_HAY = 2;
    private static final double MISMO_PISO = 1.5;

    private final List<Carril.Tramo> tramos;
    private final Suelo suelo;
    private final Supplier<String> nombres;
    /** Los puntos que hay que poner dentro de cada tramo que ya existía. */
    private final Map<Carril.Tramo, List<Huella>> dentro = new HashMap<>();

    /** @param nombres da un nombre libre cada vez */
    Enlaces(List<Carril.Tramo> tramos, Suelo suelo, Supplier<String> nombres) {
        this.tramos = tramos;
        this.suelo = suelo;
        this.nombres = nombres;
    }

    /** La misma calle, pasando por los puntos que la unen con las demás. */
    List<Calzada.Tramo> unir(List<Calzada.Tramo> calle) {
        List<Calzada.Tramo> unida = new ArrayList<>();
        for (Calzada.Tramo tramo : calle) {
            List<Huella> puntos = new ArrayList<>(List.of(tramo.puntos().getFirst()));
            for (int i = 1; i < tramo.puntos().size(); i++) {
                puntos.addAll(cruces(tramo.puntos().get(i - 1), tramo.puntos().get(i)));
                puntos.add(tramo.puntos().get(i));
            }
            unida.add(new Calzada.Tramo(puntos, tramo.ancho()));
        }
        Huella alPrincipio = punta(unida.getFirst().puntos().getFirst(), unida);
        if (alPrincipio != null) {
            unida.addFirst(new Calzada.Tramo(List.of(alPrincipio, unida.getFirst().puntos().getFirst()), unida.getFirst().ancho()));
        }
        Huella alFinal = punta(unida.getLast().puntos().getLast(), unida);
        if (alFinal != null) {
            unida.addLast(new Calzada.Tramo(List.of(unida.getLast().puntos().getLast(), alFinal), unida.getLast().ancho()));
        }
        return unida;
    }

    /** Los puntos por los que ahora pasa cada tramo que ya existía, con sus dos extremos. */
    List<List<Huella>> partidos() {
        List<List<Huella>> partidos = new ArrayList<>();
        dentro.forEach((tramo, nuevos) -> {
            List<Huella> todos = new ArrayList<>(nuevos);
            todos.sort(Comparator.comparingDouble(uno -> tramo.parte(uno.x(), uno.z())));
            todos.addFirst(existente(tramo.a()));
            todos.addLast(existente(tramo.b()));
            partidos.add(todos);
        });
        return partidos;
    }

    private static Huella existente(Punto punto) {
        return new Huella(punto.nombre(), punto.x(), punto.y(), punto.z(), punto.estrecho());
    }

    /** Dónde cruza ese pedazo a las otras calles, en orden. */
    private List<Huella> cruces(Huella p, Huella q) {
        double x = q.x() - p.x();
        double z = q.z() - p.z();
        double largo = Math.hypot(x, z);
        List<Huella> cruces = new ArrayList<>();
        for (Carril.Tramo tramo : tramos) {
            double otroX = tramo.b().x() - tramo.a().x();
            double otroZ = tramo.b().z() - tramo.a().z();
            double cruz = x * otroZ - z * otroX;
            if (largo < 1e-6 || Math.abs(cruz) < 0.3 * largo * tramo.largo()) {
                continue;
            }
            double enNueva = ((tramo.a().x() - p.x()) * otroZ - (tramo.a().z() - p.z()) * otroX) / cruz;
            double enOtra = ((tramo.a().x() - p.x()) * z - (tramo.a().z() - p.z()) * x) / cruz;
            double altura = p.y() + (q.y() - p.y()) * enNueva;
            if (enNueva < 0 || enNueva > 1 || enOtra < 0 || enOtra > 1 || Math.abs(tramo.altura(enOtra) - altura) > MISMO_PISO) {
                continue;
            }
            Huella ahi = new Huella(null, p.x() + x * enNueva, altura, p.z() + z * enNueva, false);
            if (!suelo.seCamina(p, ahi) || !suelo.seCamina(ahi, q)) {
                continue;
            }
            Huella cruce = en(tramo, ahi.x(), altura, ahi.z());
            if (!cruces.contains(cruce) && !cruce.punto().equals(p.punto()) && !cruce.punto().equals(q.punto())) {
                cruces.add(cruce);
            }
        }
        cruces.sort(Comparator.comparingDouble(uno -> uno.distancia(p.x(), p.y(), p.z())));
        return cruces;
    }

    /** El punto de ese tramo que queda ahí: uno que ya estaba cerca, o uno nuevo. */
    private Huella en(Carril.Tramo tramo, double x, double y, double z) {
        for (Punto extremo : List.of(tramo.a(), tramo.b())) {
            if (Math.hypot(extremo.x() - x, extremo.z() - z) < YA_HAY) {
                return existente(extremo);
            }
        }
        List<Huella> suyos = dentro.computeIfAbsent(tramo, nuevo -> new ArrayList<>());
        for (Huella otro : suyos) {
            if (otro.distancia(x, otro.y(), z) < YA_HAY) {
                return otro;
            }
        }
        double altura = suelo.altura(x, z, y);
        Huella nuevo = new Huella(nombres.get(), x, Double.isNaN(altura) ? y : altura, z, false);
        suyos.add(nuevo);
        return nuevo;
    }

    /** Si una punta quedó a media calle, el punto de esa calle con el que se une. Null si no hace falta. */
    private Huella punta(Huella punta, List<Calzada.Tramo> calle) {
        for (Carril.Tramo tramo : tramos) {
            boolean yaUnida = tramo.a().nombre().equals(punta.punto()) || tramo.b().nombre().equals(punta.punto());
            if (yaUnida) {
                return null;
            }
        }
        for (Carril.Tramo tramo : tramos) {
            double parte = tramo.parte(punta.x(), punta.z());
            if (parte < 0 || parte > 1 || Math.abs(tramo.aLaDerecha(punta.x(), punta.z())) > Math.max(tramo.ancho(), 2) / 2 + 1.5
                    || Math.abs(tramo.altura(parte) - punta.y()) > MISMO_PISO) {
                continue;
            }
            Huella centro = tramo.aEsaAltura(parte, 0);
            List<Huella> suyos = dentro.getOrDefault(tramo, List.of());
            boolean yaCruza = calle.stream().flatMap(uno -> uno.puntos().stream()).anyMatch(uno -> suyos.contains(uno)
                    || tramo.a().nombre().equals(uno.punto()) || tramo.b().nombre().equals(uno.punto()));
            if (!yaCruza && suelo.seCamina(punta, centro)) {
                return en(tramo, centro.x(), centro.y(), centro.z());
            }
        }
        return null;
    }
}
