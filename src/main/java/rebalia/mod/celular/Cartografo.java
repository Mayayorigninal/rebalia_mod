package rebalia.mod.celular;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import rebalia.mod.casas.Casa;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Posicion;
import rebalia.mod.datos.Punto;
import rebalia.mod.poblacion.Poblacion;
import rebalia.mod.poblacion.Vecino;

/** Junta lo que el mapa del celular dibuja sobre el suelo: calles, casas, lugares con nombre y dónde anda cada quien. */
final class Cartografo {
    /** Más lejos no cabe en la pantalla ni con el mapa alejado. */
    private static final int ALCANCE = 256;

    private final double x;
    private final double z;
    private final String mundo;

    private Cartografo(ServerPlayer jugador) {
        this.x = jugador.getX();
        this.z = jugador.getZ();
        this.mundo = jugador.level().dimension().location().toString();
    }

    static RedDelCelular.Mapa mapa(ServerPlayer jugador, Poblacion poblacion) {
        var este = new Cartografo(jugador);
        Datos datos = poblacion.datos();
        List<RedDelCelular.Tramo> calles = new ArrayList<>();
        for (Punto[] tramo : datos.caminos().tramos()) {
            Punto a = tramo[0];
            Punto b = tramo[1];
            if (este.cerca(a.mundo(), a.x(), a.z()) || este.cerca(b.mundo(), b.x(), b.z())) {
                calles.add(new RedDelCelular.Tramo(Mth.floor(a.x()), Mth.floor(a.z()), Mth.floor(b.x()), Mth.floor(b.z()),
                        (int) Math.round(datos.caminos().ancho(a.nombre(), b.nombre()))));
            }
        }
        List<RedDelCelular.EnElMapa> casas = new ArrayList<>();
        for (Casa casa : datos.casas().todas().values()) {
            Punto centro = datos.caminos().punto(casa.id());
            if (centro == null || !este.cerca(casa.mundo(), centro.x(), centro.z())) {
                continue;
            }
            Casa.Caja caja = casa.caja();
            casas.add(caja == null ? este.punto(casa.id(), casa.nombre(), centro.x(), centro.z())
                    : new RedDelCelular.EnElMapa(casa.id(), casa.nombre(), caja.x1(), caja.z1(), caja.x2(), caja.z2()));
        }
        // Los puntos de adentro de una casa se llaman como ella, y ya sale su cuadro.
        Set<String> deCasas = datos.casas().todas().values().stream().map(Casa::nombre).collect(Collectors.toSet());
        List<RedDelCelular.EnElMapa> lugares = datos.caminos().puntos().stream()
                .filter(punto -> punto.seLlama() != null && !deCasas.contains(punto.seLlama()) && este.cerca(punto.mundo(), punto.x(), punto.z()))
                .map(punto -> este.punto(punto.nombre(), punto.seLlama(), punto.x(), punto.z())).toList();
        List<RedDelCelular.EnElMapa> vecinos = new ArrayList<>();
        for (Vecino vecino : poblacion.vecinos()) {
            if (poblacion.nivel(vecino) == jugador.serverLevel() && !vecino.falta()) {
                Posicion p = Celular.donde(vecino, jugador.serverLevel());
                if (este.cerca(este.mundo, p.x, p.z)) {
                    vecinos.add(este.punto(vecino.ficha().id(), vecino.ficha().nombre(), p.x, p.z));
                }
            }
        }
        return new RedDelCelular.Mapa(calles, casas, lugares, vecinos);
    }

    private boolean cerca(String deCual, double otraX, double otraZ) {
        return deCual.equals(mundo) && Math.abs(otraX - x) <= ALCANCE && Math.abs(otraZ - z) <= ALCANCE;
    }

    private RedDelCelular.EnElMapa punto(String id, String nombre, double enX, double enZ) {
        return new RedDelCelular.EnElMapa(id, nombre, Mth.floor(enX), Mth.floor(enZ), Mth.floor(enX), Mth.floor(enZ));
    }
}
