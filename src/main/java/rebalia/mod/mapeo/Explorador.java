package rebalia.mod.mapeo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import rebalia.mod.casas.Casa;
import rebalia.mod.casas.Casa.Lugar;
import rebalia.mod.casas.Casa.Sitio;
import rebalia.mod.casas.Mueble;
import rebalia.mod.datos.Faena;
import rebalia.mod.mapeo.Vista.Bloque;
import rebalia.mod.mapeo.Vista.Celda;

/**
 * Entiende una casa entera a partir de su puerta: qué queda adentro, dónde están sus camas, asientos y puestos, por dónde se
 * camina y cómo se llega a la calle. También sirve para un taller sin paredes y para un corral.
 */
public final class Explorador {
    private static final int LEJOS_DE_LA_CALLE = 24;
    /** En una parcela, un puesto cada tantos bloques. */
    private static final double ENTRE_CULTIVOS = 4;
    private static final double ENTRE_PUESTOS = 1.5;

    /** Un pedazo de calle, para saber a cuál se llega. */
    public record Tramo(Lugar a, Lugar b, double ancho) {
        double distancia(Lugar otro) {
            double dx = b.x() - a.x();
            double dz = b.z() - a.z();
            double largo = dx * dx + dz * dz;
            double parte = largo == 0 ? 0 : Math.clamp(((otro.x() - a.x()) * dx + (otro.z() - a.z()) * dz) / largo, 0, 1);
            return Math.abs(a.y() + (b.y() - a.y()) * parte - otro.y()) > 1.5 ? Double.MAX_VALUE
                    : Math.hypot(a.x() + dx * parte - otro.x(), a.z() + dz * parte - otro.z());
        }
    }

    /**
     * Lo que se entendió.
     *
     * @param casa       con el id y el archivo vacíos: eso lo pone quien la guarda
     * @param paraGuardar cuántos cofres y barriles tiene
     * @param avisos     lo que conviene arreglar, en palabras
     */
    public record Hallazgo(Casa casa, int paraGuardar, List<String> avisos) {
    }

    private final Vista vista;
    private final List<Tramo> calles;
    private final String mundo;
    private final List<String> avisos = new ArrayList<>();
    private Cuartos cuartos;

    public Explorador(Vista vista, String mundo, List<Tramo> calles) {
        this.vista = vista;
        this.mundo = mundo;
        this.calles = calles;
    }

    static boolean esCultivo(Mueble mueble) {
        return mueble.tipo() == Mueble.Tipo.PUESTO && Faena.delOficio(mueble.oficio()) == Faena.COSECHAR;
    }

    /**
     * La casa de esa puerta, o el lugar techado alrededor de ese mueble.
     *
     * @throws IllegalStateException con lo que hay que arreglar, si no se puede saber qué queda adentro
     */
    public Hallazgo mirar(Bloque bloque) {
        Mueble mueble = vista.mueble(bloque);
        boolean porton = mueble != null && mueble.tipo() == Mueble.Tipo.PORTON;
        cuartos = new Cuartos(vista, !porton, bloque.x(), bloque.z());
        return mueble != null && mueble.esPuerta() ? porLaPuerta(bloque, porton) : porDentro(bloque);
    }

    // ---- Qué queda adentro ----

    private Hallazgo porLaPuerta(Bloque bloque, boolean porton) {
        double suelo = vista.suelo(bloque.x(), bloque.z(), bloque.y());
        if (Double.isNaN(suelo)) {
            throw new IllegalStateException("esa puerta está tapada: no cabe una persona");
        }
        var puerta = new Celda(bloque.x(), suelo, bloque.z());
        var adentro = new Adentro(puerta);
        if (adentro.celdas.isEmpty()) {
            Cuartos.Cuarto casi = adentro.abiertos.stream().max(Comparator.comparingInt(cuarto -> cuarto.celdas().size())).orElse(null);
            throw new IllegalStateException(porton ? "ese portón no encierra nada, o el corral mide más de 48 bloques. Revisa que la cerca dé toda la vuelta"
                    : casi == null || casi.huecos().isEmpty() ? "no encuentro un cuarto con techo detrás de esa puerta"
                    : "la casa no está cerrada: hay un hueco sin techo en " + donde(casi.huecos().getLast())
                    + ". Tápalo, o ponle una puerta si es una salida");
        }
        return armar(adentro.celdas, adentro.porDentro, adentro.salidas.isEmpty() ? List.of(puerta) : adentro.salidas, List.of());
    }

    /** Todos los cuartos a los que se llega desde una puerta, y cuáles de sus puertas dan a la calle. */
    private final class Adentro {
        private final Set<Celda> celdas = new LinkedHashSet<>();
        private final Set<Celda> porDentro = new LinkedHashSet<>();
        private final List<Celda> salidas = new ArrayList<>();
        private final List<Cuartos.Cuarto> abiertos = new ArrayList<>();

        Adentro(Celda primera) {
            Set<Celda> vistas = new HashSet<>(Set.of(primera));
            Deque<Celda> cola = new ArrayDeque<>(vistas);
            while (!cola.isEmpty()) {
                Celda puerta = cola.poll();
                boolean sale = false;
                for (Celda lado : losLados(puerta)) {
                    if (!celdas.contains(lado)) {
                        Cuartos.Cuarto cuarto = cuartos.desde(List.of(lado));
                        if (cuarto.cerrado()) {
                            celdas.addAll(cuarto.celdas());
                            cuarto.puertas().stream().filter(vistas::add).forEach(cola::add);
                        } else {
                            sale = true;
                            abiertos.add(cuarto);
                        }
                    }
                }
                if (!sale) {
                    porDentro.add(puerta);
                } else if (salidas.stream().noneMatch(otra -> otra.lugar().distancia(puerta.lugar()) < 1.5)) {
                    // Las dos hojas de un portal son una sola salida.
                    salidas.add(puerta);
                }
            }
        }
    }

    private List<Celda> losLados(Celda puerta) {
        List<Celda> lados = new ArrayList<>();
        cuartos.vecinas(puerta, lado -> {
            if (!cuartos.esPuerta(lado)) {
                lados.add(lado);
            }
        });
        return lados;
    }

    private Hallazgo porDentro(Bloque bloque) {
        Bloque principal = vista.principal(bloque);
        List<Celda> junto = new ArrayList<>(cuartos.junto(bloque));
        junto.addAll(cuartos.junto(principal));
        if (junto.isEmpty()) {
            throw new IllegalStateException("nadie puede pararse junto a ese bloque: está rodeado");
        }
        Cuartos.Cuarto cuarto = cuartos.desde(junto);
        if (cuarto.cerrado() && !cuarto.puertas().isEmpty()) {
            Celda puerta = cuarto.puertas().iterator().next();
            var adentro = new Adentro(puerta);
            return armar(adentro.celdas, adentro.porDentro, adentro.salidas.isEmpty() ? List.of(puerta) : adentro.salidas, List.of());
        }
        if (cuarto.celdas().isEmpty()) {
            // Al aire libre: solo ese mueble.
            return armar(new LinkedHashSet<>(junto), Set.of(), List.of(), junto);
        }
        return armar(cuarto.celdas(), Set.of(), List.of(), cuarto.huecos());
    }

    static String donde(Celda celda) {
        return celda.x() + ", " + celda.pies().y() + ", " + celda.z();
    }

    // ---- Los muebles y los pasillos ----

    /** @param huecos por dónde se sale de un lugar sin paredes */
    private Hallazgo armar(Set<Celda> celdas, Set<Celda> porDentro, List<Celda> salidas, List<Celda> huecos) {
        Predicate<Celda> esDeAqui = celda -> celdas.contains(celda) || porDentro.contains(celda) || salidas.contains(celda);
        Afuera calle = salidas.isEmpty() ? aLaCalle(huecos, esDeAqui) : aLaCalle(losLados(salidas.getFirst()), esDeAqui);
        Celda inicio = !salidas.isEmpty() ? salidas.getFirst() : calle != null ? calle.desde : celdas.iterator().next();
        var recorrido = new Recorrido(vista, cuartos, inicio, esDeAqui, null);
        var muebles = new Muebles(celdas, recorrido);
        List<List<Lugar>> pasillos = new ArrayList<>();
        if (calle != null) {
            List<Celda> afuera = new ArrayList<>(calle.pasillo.reversed());
            if (!salidas.isEmpty()) {
                afuera.add(inicio);
            }
            anotar(pasillos, afuera);
        }
        List<Celda> aDonde = new ArrayList<>(muebles.celdas());
        aDonde.addAll(salidas.subList(Math.min(1, salidas.size()), salidas.size()));
        aDonde.stream().filter(recorrido::llega).sorted(Comparator.comparingDouble(recorrido::cuanto))
                .forEach(celda -> anotar(pasillos, recorrido.pasillo(celda)));
        for (Celda otra : salidas.subList(Math.min(1, salidas.size()), salidas.size())) {
            Afuera suya = aLaCalle(losLados(otra), esDeAqui);
            if (suya != null && suya.llego) {
                List<Celda> camino = new ArrayList<>(suya.pasillo.reversed());
                camino.add(otra);
                anotar(pasillos, camino);
            }
        }
        if (calle != null && !calle.llego) {
            avisos.add(calles.stream().anyMatch(tramo -> tramo.distancia(calle.desde.lugar()) <= LEJOS_DE_LA_CALLE)
                    ? "hay una calle cerca, pero no se llega caminando desde aquí. Revisa qué estorba"
                    : "ninguna calle pasa a menos de " + LEJOS_DE_LA_CALLE + " bloques. Márcala con el celular y la casa se une sola");
        }
        var casa = new Casa("", "", 0, null, mundo, caja(celdas), salidas.stream().map(puerta -> new Sitio(puerta.lugar(), Float.NaN, null)).toList(),
                muebles.sitios(Mueble.Tipo.CAMA), muebles.sitios(Mueble.Tipo.ASIENTO), muebles.sitios(Mueble.Tipo.PUESTO), List.copyOf(pasillos));
        return new Hallazgo(casa, muebles.paraGuardar, List.copyOf(avisos));
    }

    private static void anotar(List<List<Lugar>> pasillos, List<Celda> celdas) {
        if (celdas.size() > 1) {
            pasillos.add(celdas.stream().map(Celda::lugar).toList());
        }
    }

    /** @param pasillo de la salida a la calle, o solo la salida si no se llega */
    private record Afuera(Celda desde, List<Celda> pasillo, boolean llego) {
    }

    private Afuera aLaCalle(List<Celda> lados, Predicate<Celda> esDeAqui) {
        List<Celda> afuera = lados.stream().filter(celda -> !esDeAqui.test(celda) || lados.size() == 1).toList();
        Afuera mejor = null;
        double menor = Double.MAX_VALUE;
        // Un taller sin paredes tiene muchos huecos, y casi todos dan a lo mismo: basta probar desde los más cercanos a una calle.
        for (Celda desde : afuera.stream().sorted(Comparator.comparingDouble(this::aLaMasCercana)).limit(4).toList()) {
            var recorrido = new Recorrido(vista, cuartos, desde, celda -> !esDeAqui.test(celda)
                    && Math.abs(celda.x() - desde.x()) <= LEJOS_DE_LA_CALLE && Math.abs(celda.z() - desde.z()) <= LEJOS_DE_LA_CALLE,
                    calles.isEmpty() ? celda -> true : this::estaEnLaCalle);
            Celda meta = calles.isEmpty() ? null : recorrido.meta();
            if (meta != null && recorrido.cuanto(meta) < menor) {
                menor = recorrido.cuanto(meta);
                List<Celda> pasillo = recorrido.pasillo(meta);
                mejor = new Afuera(desde, pasillo.isEmpty() ? List.of(desde) : pasillo, true);
            } else if (mejor == null) {
                mejor = new Afuera(desde, List.of(desde), false);
            }
        }
        return mejor;
    }

    private double aLaMasCercana(Celda celda) {
        return calles.stream().mapToDouble(tramo -> tramo.distancia(celda.lugar())).min().orElse(0);
    }

    private boolean estaEnLaCalle(Celda celda) {
        return calles.stream().anyMatch(tramo -> tramo.distancia(celda.lugar()) <= Math.max(0.8, tramo.ancho / 2 - 0.5));
    }

    /** Con sus paredes, su piso y su techo. */
    private static Casa.Caja caja(Set<Celda> celdas) {
        double[] a = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE};
        double[] b = {-Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (Celda celda : celdas) {
            double[] suya = {celda.x(), celda.pies().y(), celda.z()};
            for (int i = 0; i < 3; i++) {
                a[i] = Math.min(a[i], suya[i] - 1);
                b[i] = Math.max(b[i], suya[i] + (i == 1 ? 3 : 1));
            }
        }
        return Casa.Caja.de(a, b);
    }

    /** Dónde se para quien usa cada cosa. */
    private final class Muebles {
        private final Map<Bloque, Mueble> cuales = new LinkedHashMap<>();
        private final Map<Bloque, Set<Celda>> desde = new LinkedHashMap<>();
        private final Map<Bloque, Celda> elegidas = new LinkedHashMap<>();
        private int paraGuardar;

        Muebles(Set<Celda> celdas, Recorrido recorrido) {
            celdas.stream().sorted(Comparator.comparingInt((Celda celda) -> celda.pies().y()).thenComparingInt(Celda::z).thenComparingInt(Celda::x))
                    .forEach(this::alrededor);
            paraGuardar = (int) cuales.values().stream().filter(uno -> uno.tipo() == Mueble.Tipo.GUARDAR).count();
            cuales.values().removeIf(uno -> uno.tipo() != Mueble.Tipo.CAMA && uno.tipo() != Mueble.Tipo.ASIENTO && uno.tipo() != Mueble.Tipo.PUESTO);
            for (Bloque bloque : cuales.keySet()) {
                if (cuales.get(bloque).tipo() != Mueble.Tipo.PUESTO || !hayOtroIgual(bloque)) {
                    desde.get(bloque).stream().filter(recorrido::llega)
                            .min(Comparator.comparingDouble(celda -> incomodidad(bloque, celda) + recorrido.cuanto(celda) * 0.01))
                            .ifPresent(celda -> elegidas.put(bloque, celda));
                }
            }
            long solas = cuales.entrySet().stream().filter(par -> par.getValue().tipo() == Mueble.Tipo.CAMA && !elegidas.containsKey(par.getKey())).count();
            if (solas > 0) {
                avisos.add(solas == 1 ? "hay una cama a la que no se puede llegar" : "hay " + solas + " camas a las que no se puede llegar");
            }
        }

        private void alrededor(Celda celda) {
            Bloque pies = celda.pies();
            for (int alto = 0; alto <= 1; alto++) {
                for (int lado = 0; lado < 4; lado++) {
                    anotar(new Bloque(pies.x() + (lado == 0 ? 1 : lado == 1 ? -1 : 0), pies.y() + alto, pies.z() + (lado == 2 ? 1 : lado == 3 ? -1 : 0)), celda);
                }
            }
            anotar(celda.piso(), celda);
        }

        private void anotar(Bloque bloque, Celda celda) {
            Mueble mueble = vista.mueble(bloque);
            if (mueble != null) {
                Bloque principal = vista.principal(bloque);
                cuales.putIfAbsent(principal, mueble);
                desde.computeIfAbsent(principal, nuevo -> new LinkedHashSet<>()).add(celda);
            }
        }

        /** Cuatro mesas de trabajo juntas son un solo puesto. */
        private boolean hayOtroIgual(Bloque bloque) {
            Mueble mueble = cuales.get(bloque);
            double entre = esCultivo(mueble) ? ENTRE_CULTIVOS : ENTRE_PUESTOS;
            return elegidas.keySet().stream().anyMatch(otro -> mueble.equals(cuales.get(otro))
                    && Math.hypot(otro.x() - bloque.x(), otro.z() - bloque.z()) < entre && Math.abs(otro.y() - bloque.y()) < 2);
        }

        /** Mejor donde ese mueble sea el más cercano de su tipo y nadie más se vaya a parar: el NPC usa el que tenga más a la mano. */
        private double incomodidad(Bloque bloque, Celda celda) {
            Mueble.Tipo tipo = cuales.get(bloque).tipo();
            double distancia = bloque.distancia(celda);
            boolean hayOtroMasCerca = tipo != Mueble.Tipo.PUESTO && cuales.entrySet().stream().anyMatch(par ->
                    par.getValue().tipo() == tipo && !par.getKey().equals(bloque) && par.getKey().distancia(celda) <= distancia);
            return distancia + (hayOtroMasCerca ? 100 : 0) + (elegidas.containsValue(celda) ? 50 : 0);
        }

        Set<Celda> celdas() {
            return new LinkedHashSet<>(elegidas.values());
        }

        List<Sitio> sitios(Mueble.Tipo tipo) {
            return elegidas.entrySet().stream().filter(par -> cuales.get(par.getKey()).tipo() == tipo).map(par -> {
                Mueble mueble = cuales.get(par.getKey());
                Celda celda = par.getValue();
                boolean encima = par.getKey().x() == celda.x() && par.getKey().z() == celda.z();
                float mira = tipo != Mueble.Tipo.PUESTO || encima ? Float.NaN
                        : Math.round(Math.toDegrees(Math.atan2(celda.x() - par.getKey().x(), par.getKey().z() - celda.z())));
                return new Sitio(celda.lugar(), mira, mueble.oficio());
            }).toList();
        }
    }
}
