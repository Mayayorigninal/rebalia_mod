package rebalia.mod.poblacion;

import java.util.List;
import net.minecraft.server.level.ServerLevel;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Caminos;
import rebalia.mod.datos.Punto;
import rebalia.mod.datos.Ruta;
import rebalia.mod.mente.Cambio;
import rebalia.mod.mente.Necesidad;
import rebalia.mod.mente.Personas;
import rebalia.mod.mente.Tipo;
import rebalia.mod.mente.Voluntad;
import rebalia.mod.rutina.Tramo;

/** Lo que alguien sabe de su pueblo para decidir a dónde ir: quién está dónde y qué le queda cerca. */
final class Quehaceres implements Voluntad.Mapa {
    /** Más lejos que esto, en bloques de camino, no va por gusto. */
    private static final double LEJOS = 160;

    private final Poblacion poblacion;

    Quehaceres(Poblacion poblacion) {
        this.poblacion = poblacion;
    }

    private Vecino vecino(String persona) {
        Vecino suyo = poblacion.vecino(Personas.id(persona));
        return suyo == null || suyo.falta() || poblacion.nivel(suyo) == null ? null : suyo;
    }

    private Tramo tramo(Vecino vecino, long hora) {
        ServerLevel nivel = poblacion.nivel(vecino);
        // El plan de hoy, aunque se pregunte por un rato después.
        var plan = vecino.plan(Poblacion.hora(nivel), Poblacion.ritmo(nivel));
        return plan.sirve(hora, Poblacion.ritmo(nivel)) ? plan.tramo(hora) : null;
    }

    private Caminos caminos() {
        return poblacion.datos().caminos();
    }

    @Override
    public boolean libre(String persona, long hora, boolean urgente) {
        Vecino suyo = vecino(persona);
        Tramo toca = suyo == null || suyo.ficha().alma().tipo() != Tipo.ALDEANO ? null : tramo(suyo, hora);
        return toca != null && Cambio.seDeja(toca.paso().actividad(), urgente);
    }

    @Override
    public String donde(String persona, String quienVa, long hora) {
        Vecino suyo = vecino(persona);
        Tramo toca = suyo == null ? null : tramo(suyo, hora);
        if (toca == null || toca.actividad() == Actividad.DORMIR || toca.paso().puntos().size() > 1) {
            return null;
        }
        return llega(quienVa, toca.destino().nombre()) ? toca.destino().nombre() : null;
    }

    private boolean llega(String persona, String punto) {
        Vecino suyo = vecino(persona);
        if (suyo == null) {
            return false;
        }
        String desde = suyo.ficha().pasos().getFirst().puntos().getFirst();
        Ruta ruta = desde.equals(punto) ? null : caminos().ruta(desde, punto);
        return desde.equals(punto) || ruta != null && ruta.largo() < LEJOS;
    }

    @Override
    public String casa(String persona) {
        Vecino suyo = vecino(persona);
        return suyo == null ? null : suyo.ficha().pasos().stream().filter(paso -> paso.actividad() == Actividad.DORMIR)
                .map(paso -> paso.puntos().getFirst()).findFirst().orElse(null);
    }

    @Override
    public List<String> para(String persona, Necesidad cual) {
        return caminos().puntos().stream().filter(punto -> punto.sirvePara().contains(cual.nombre())).map(Punto::nombre)
                .filter(punto -> llega(persona, punto)).toList();
    }
}
