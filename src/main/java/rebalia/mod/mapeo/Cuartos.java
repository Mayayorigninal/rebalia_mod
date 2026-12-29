package rebalia.mod.mapeo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import rebalia.mod.casas.Mueble;
import rebalia.mod.mapeo.Vista.Bloque;
import rebalia.mod.mapeo.Vista.Celda;

/** Separa el adentro del afuera: a dónde se llega desde un lugar sin cruzar puertas ni salir de su techo. */
final class Cuartos {
    private static final int LIMITE = 4096;
    private static final int RADIO = 24;
    private static final int[][] LADOS = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};

    /**
     * Un cuarto, o lo que se alcanzó a ver de afuera.
     *
     * @param cerrado si no hay por dónde salir más que por sus puertas
     * @param puertas las que se tocan desde aquí
     * @param huecos  los primeros lugares sin techo a los que se llega
     */
    record Cuarto(Set<Celda> celdas, boolean cerrado, Set<Celda> puertas, List<Celda> huecos) {
    }

    private final Vista vista;
    /** En un corral no hay techo: ahí el adentro es lo que rodea la cerca. */
    private final boolean conTecho;
    private final int desdeX;
    private final int desdeZ;

    Cuartos(Vista vista, boolean conTecho, int desdeX, int desdeZ) {
        this.vista = vista;
        this.conTecho = conTecho;
        this.desdeX = desdeX;
        this.desdeZ = desdeZ;
    }

    /** Los cuatro lugares de junto a los que se puede pasar, puertas incluidas. Nadie camina sobre su cama. */
    void vecinas(Celda celda, Consumer<Celda> cada) {
        for (int[] lado : LADOS) {
            int x = celda.x() + lado[0];
            int z = celda.z() + lado[1];
            double suelo = vista.suelo(x, z, celda.y());
            if (!Double.isNaN(suelo)) {
                var otra = new Celda(x, suelo, z);
                Mueble pisa = vista.mueble(otra.piso());
                if (pisa == null || pisa.tipo() == Mueble.Tipo.NADA || pisa.esPuerta() || Explorador.esCultivo(pisa)) {
                    cada.accept(otra);
                }
            }
        }
    }

    boolean esPuerta(Celda celda) {
        Mueble aqui = vista.mueble(celda.pies());
        return aqui != null && aqui.esPuerta();
    }

    /** Quienes se pararían junto a ese bloque. */
    List<Celda> junto(Bloque bloque) {
        List<Celda> cerca = new ArrayList<>();
        vecinas(new Celda(bloque.x(), bloque.y(), bloque.z()), cada -> {
            if (!esPuerta(cada)) {
                cerca.add(cada);
            }
        });
        return cerca;
    }

    Cuarto desde(Collection<Celda> semillas) {
        Set<Celda> celdas = new LinkedHashSet<>();
        Set<Celda> puertas = new LinkedHashSet<>();
        List<Celda> huecos = new ArrayList<>();
        Deque<Celda> cola = new ArrayDeque<>();
        boolean[] cerrado = {true};
        Consumer<Celda> llegar = celda -> {
            if (esPuerta(celda)) {
                puertas.add(celda);
            } else if (conTecho && !vista.techo(celda)) {
                huecos.add(celda);
                cerrado[0] = false;
            } else if (Math.abs(celda.x() - desdeX) > RADIO || Math.abs(celda.z() - desdeZ) > RADIO || celdas.size() >= LIMITE) {
                cerrado[0] = false;
            } else if (celdas.add(celda)) {
                cola.add(celda);
            }
        };
        semillas.forEach(llegar);
        while (!cola.isEmpty()) {
            vecinas(cola.poll(), llegar);
        }
        return new Cuarto(celdas, cerrado[0] && !celdas.isEmpty(), puertas, huecos);
    }
}
