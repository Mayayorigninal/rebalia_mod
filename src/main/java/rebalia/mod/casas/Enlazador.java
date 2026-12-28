package rebalia.mod.casas;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;
import rebalia.mod.casas.Casa.Lugar;
import rebalia.mod.casas.Casa.Sitio;
import rebalia.mod.datos.Calle;
import rebalia.mod.datos.Caminos;
import rebalia.mod.datos.Problema;
import rebalia.mod.datos.Punto;

/**
 * Pone las casas en el mapa: cada mueble es un punto, como «casa_3_cama_1», y cada pasillo un camino. Su salida se une sola a la
 * calle más cercana, salvo que alguien ya la haya unido a mano.
 */
public final class Enlazador {
    /** Más lejos que esto, la calle ya no pasa frente a la casa. */
    private static final double CERCA = 24;
    private static final double DESNIVEL = 4;
    /** Si la salida queda así de cerca de una esquina, se une a la esquina. */
    private static final double JUNTO = 0.75;

    private final Map<String, Punto> puntos;
    private final Consumer<Problema> problemas;
    private final List<Calle> nuevas = new ArrayList<>();
    private final Map<Casa, Map<Lugar, List<String>>> porCasa = new LinkedHashMap<>();
    /** Por qué partes de cada tramo de calle salen las casas. */
    private final Map<List<String>, List<Toque>> salidas = new LinkedHashMap<>();
    /** Los nombres de los puntos que están en cada lugar de la casa que se está poniendo. */
    private Map<Lugar, List<String>> puestos;
    private final Map<String, Integer> cuantos = new HashMap<>();

    /** @param puntos los escritos a mano; aquí se agregan los de las casas, para que una calle los pueda nombrar */
    public Enlazador(Map<String, Punto> puntos, Collection<Casa> casas, Consumer<Problema> problemas) {
        this.puntos = puntos;
        this.problemas = problemas;
        casas.forEach(this::poner);
    }

    /** El mapa completo, con cada casa unida a su calle. */
    public Caminos unir(List<Calle> calles) {
        porCasa.forEach((casa, suyos) -> {
            puestos = suyos;
            aLaCalle(casa, calles);
        });
        salidas.forEach((tramo, toques) -> {
            // Todas las de un tramo van en fila, para ir de una casa a la de junto sin dar la vuelta por la esquina.
            List<String> fila = new ArrayList<>(List.of(tramo.getFirst()));
            toques.stream().sorted(Comparator.comparingDouble(Toque::parte)).forEach(toque -> fila.add(toque.nombre));
            fila.add(tramo.getLast());
            nuevas.add(new Calle(List.copyOf(fila), toques.getFirst().ancho, 0));
        });
        return new Caminos(puntos.values(), calles, nuevas);
    }

    private void poner(Casa casa) {
        puestos = new LinkedHashMap<>();
        porCasa.put(casa, puestos);
        cuantos.clear();
        for (var par : Stream.of("puerta", "cama", "asiento", "puesto").map(cual -> Map.entry(cual, casa.muebles().get(cual))).toList()) {
            for (int i = 0; i < par.getValue().size(); i++) {
                Sitio uno = par.getValue().get(i);
                anotar(casa, casa.punto(par.getKey(), i), uno.en(), uno.mira(), par.getKey().equals("puerta"));
            }
        }
        anotar(casa, casa.id(), casa.centro(), Float.NaN, false);
        Set<Lugar> salidas = salidas(casa);
        for (List<Lugar> pasillo : casa.pasillos()) {
            nuevas.add(new Calle(pasillo.stream().map(lugar -> nombre(casa, lugar, salidas)).toList(), 0, casa.linea()));
        }
        unirLosSueltos(casa);
        for (List<String> juntos : puestos.values()) {
            if (juntos.size() > 1) {
                nuevas.add(new Calle(List.copyOf(juntos), 0, casa.linea()));
            }
        }
    }

    private void anotar(Casa casa, String nombre, Lugar en, float mira, boolean estrecho) {
        if (puntos.containsKey(nombre)) {
            problemas.accept(new Problema(casa.archivo(), casa.linea(), "ya hay un punto que se llama «" + nombre
                    + "», y así se llamaría uno de la casa «" + casa.id() + "». Cámbiale el nombre a la casa o al punto"));
            return;
        }
        puntos.put(nombre, new Punto(nombre, casa.mundo(), en.x(), en.y(), en.z(), mira, 0, estrecho, casa.estaAdentro(en), casa.seLlama()));
        puestos.computeIfAbsent(lugar(en), nuevo -> new ArrayList<>()).add(nombre);
    }

    /** El que ya se anotó ahí, o ese mismo. */
    private Lugar lugar(Lugar en) {
        return puestos.keySet().stream().filter(otro -> otro.es(en)).findFirst().orElse(en);
    }

    /** Las puntas de pasillo sin ningún mueble ni puerta: por ahí se sale a la calle. */
    private Set<Lugar> salidas(Casa casa) {
        Map<Lugar, Integer> veces = new LinkedHashMap<>();
        for (List<Lugar> pasillo : casa.pasillos()) {
            for (int i = 0; i < pasillo.size(); i++) {
                Lugar aqui = pasillo.get(i);
                Lugar mismo = veces.keySet().stream().filter(aqui::es).findFirst().orElse(aqui);
                veces.merge(mismo, i == 0 || i == pasillo.size() - 1 ? 1 : 2, Integer::sum);
            }
        }
        Set<Lugar> salidas = new LinkedHashSet<>();
        veces.forEach((lugar, cuantas) -> {
            if (cuantas == 1 && !puestos.containsKey(lugar(lugar))) {
                salidas.add(lugar);
            }
        });
        return salidas;
    }

    private String nombre(Casa casa, Lugar en, Set<Lugar> salidas) {
        List<String> suyos = puestos.get(lugar(en));
        if (suyos == null) {
            String cual = salidas.stream().anyMatch(en::es) ? "afuera" : "paso";
            anotar(casa, casa.punto(cual, cuantos.merge(cual, 1, Integer::sum) - 1), en, Float.NaN, false);
            suyos = puestos.get(lugar(en));
        }
        return suyos.getFirst();
    }

    /** Lo que ningún pasillo toca se une derecho a lo más cercano que sí, empezando por la puerta. */
    private void unirLosSueltos(Casa casa) {
        Set<Lugar> unidos = new LinkedHashSet<>();
        casa.pasillos().forEach(pasillo -> pasillo.forEach(lugar -> unidos.add(lugar(lugar))));
        if (unidos.isEmpty()) {
            unidos.add(puestos.keySet().iterator().next());
        }
        for (Lugar suelto : List.copyOf(puestos.keySet())) {
            if (!unidos.contains(suelto)) {
                Lugar cerca = unidos.stream().min((a, b) -> Double.compare(a.distancia(suelto), b.distancia(suelto))).orElseThrow();
                nuevas.add(new Calle(List.of(puestos.get(cerca).getFirst(), puestos.get(suelto).getFirst()), 0, casa.linea()));
                if (casa.pasillos().isEmpty()) {
                    // Sin pasillos todo sale de la puerta: en fila, se cruzarían los muebles.
                    continue;
                }
                unidos.add(suelto);
            }
        }
    }

    // ---- La calle ----

    /** Dónde toca una casa a una calle. */
    private record Toque(String nombre, String a, String b, double ancho, double parte, Lugar en, double distancia) {
    }

    private void aLaCalle(Casa casa, List<Calle> calles) {
        Set<String> suyos = new LinkedHashSet<>();
        puestos.values().forEach(suyos::addAll);
        if (calles.stream().anyMatch(calle -> calle.puntos().stream().anyMatch(suyos::contains))) {
            return;
        }
        List<Lugar> porDonde = puestos.entrySet().stream().filter(par -> par.getValue().getFirst().startsWith(casa.id() + "_afuera_")).map(Map.Entry::getKey).toList();
        if (porDonde.isEmpty()) {
            porDonde = casa.puertas().isEmpty() ? List.of(lugar(casa.centro())) : casa.puertas().stream().map(puerta -> lugar(puerta.en())).toList();
        }
        boolean unida = false;
        int numero = 0;
        for (Lugar salida : porDonde) {
            Toque toque = masCercano(casa.mundo(), salida, calles);
            if (toque != null) {
                unida = true;
                unir(casa, puestos.get(salida).getFirst(), toque, numero++);
            }
        }
        if (!unida && !calles.isEmpty()) {
            problemas.accept(new Problema(casa.archivo(), casa.linea(), "ninguna calle pasa a menos de " + (int) CERCA + " bloques de la casa «"
                    + casa.id() + "»: sus vecinos aparecerán adentro sin caminar. Marca una calle cerca de su puerta", false));
        }
    }

    private void unir(Casa casa, String salida, Toque toque, int numero) {
        double largo = new Lugar(puntos.get(toque.a).x(), puntos.get(toque.a).y(), puntos.get(toque.a).z())
                .distancia(new Lugar(puntos.get(toque.b).x(), puntos.get(toque.b).y(), puntos.get(toque.b).z()));
        String donde;
        if (toque.parte * largo < JUNTO) {
            donde = toque.a;
        } else if ((1 - toque.parte) * largo < JUNTO) {
            donde = toque.b;
        } else {
            donde = casa.punto("salida", numero);
            puntos.put(donde, new Punto(donde, casa.mundo(), toque.en.x(), toque.en.y(), toque.en.z(), Float.NaN, 0, false));
            salidas.computeIfAbsent(List.of(toque.a, toque.b), nuevo -> new ArrayList<>())
                    .add(new Toque(donde, toque.a, toque.b, toque.ancho, toque.parte, toque.en, toque.distancia));
        }
        nuevas.add(new Calle(List.of(salida, donde), 0, casa.linea()));
    }

    private Toque masCercano(String mundo, Lugar salida, List<Calle> calles) {
        Toque mejor = null;
        for (Calle calle : calles) {
            for (int i = 1; i < calle.puntos().size(); i++) {
                Punto a = puntos.get(calle.puntos().get(i - 1));
                Punto b = puntos.get(calle.puntos().get(i));
                if (!a.mundo().equals(mundo)) {
                    continue;
                }
                double dx = b.x() - a.x();
                double dz = b.z() - a.z();
                double largo = dx * dx + dz * dz;
                double parte = largo == 0 ? 0 : Math.max(0, Math.min(1, ((salida.x() - a.x()) * dx + (salida.z() - a.z()) * dz) / largo));
                var en = new Lugar(a.x() + dx * parte, a.y() + (b.y() - a.y()) * parte, a.z() + dz * parte);
                double distancia = Math.hypot(en.x() - salida.x(), en.z() - salida.z());
                if (distancia <= CERCA && Math.abs(en.y() - salida.y()) <= DESNIVEL && (mejor == null || distancia < mejor.distancia)) {
                    mejor = new Toque("", a.nombre(), b.nombre(), calle.ancho(), parte, en, distancia);
                }
            }
        }
        return mejor;
    }
}
