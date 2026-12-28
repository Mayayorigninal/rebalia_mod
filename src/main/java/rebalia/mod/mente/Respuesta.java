package rebalia.mod.mente;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Lo que un jugador puede contestar cuando alguien le reclama o le agradece algo, y cómo lo toma esa persona. */
public enum Respuesta {
    DISCULPA, JUSTIFICA, NIEGA, PREGUNTA_POR, POR_MI, POR_EL, GRACIAS;

    /** Cómo lo toma. */
    public static final List<String> FINES = List.of("acepta", "duda", "rechaza", "cree", "descubierto");
    /** Desde aquí se da cuenta de que le mienten, aunque no lo haya visto. */
    private static final double SEGURO = 70;

    public String nombre() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static List<String> nombres() {
        return Arrays.stream(values()).map(Respuesta::nombre).toList();
    }

    public static Respuesta conNombre(String nombre) {
        return Arrays.stream(values()).filter(una -> una.nombre().equals(nombre)).findFirst().orElse(null);
    }

    /** Cambia lo que siente por él y devuelve uno de {@link #FINES}, o null si solo contesta. */
    public String dar(Asunto asunto) {
        Interior interior = asunto.interior();
        Lazo lazo = interior.lazo();
        return switch (this) {
            case DISCULPA -> disculpa(asunto, lazo);
            case JUSTIFICA -> {
                boolean deAcuerdo = asunto.papel() == Papel.ENEMIGO || asunto.papel() == Papel.BENEFICIADO
                        || asunto.papel() != Papel.VICTIMA && asunto.papel() != Papel.FAMILIA && Sentir.juicio(interior.mente().caracter, asunto.hecho()) > 0;
                interior.mover(deAcuerdo ? new Lazo.Cambia(2, 0, 3, 0) : new Lazo.Cambia(-4, -3, -4, 0));
                yield deAcuerdo ? "acepta" : "rechaza";
            }
            case NIEGA -> niega(asunto, lazo);
            case PREGUNTA_POR -> mueve(interior, 2, 2);
            case POR_MI -> mueve(interior, 0, 3);
            case POR_EL -> mueve(interior, 2, 1);
            case GRACIAS -> mueve(interior, 1, 1);
        };
    }

    private static String mueve(Interior interior, double carino, double confianza) {
        interior.mover(new Lazo.Cambia(carino, confianza, 0, 0));
        return null;
    }

    /** Depende de quién es, de cuánto le dolió y de si se fía de él. */
    private static String disculpa(Asunto asunto, Lazo lazo) {
        Interior interior = asunto.interior();
        Caracter suyo = interior.mente().caracter;
        double cuanto = 25 + 25 * suyo.inclina(Rasgo.BONDAD) - 25 * suyo.inclina(Rasgo.ORGULLO) + 0.3 * lazo.confianza() - 0.6 * asunto.vivencia().fuerza();
        if (cuanto <= -18) {
            return "rechaza";
        }
        boolean acepta = cuanto > 12;
        if (acepta) {
            interior.sentir("disculpa");
        }
        interior.mover(new Lazo.Cambia(acepta ? 9 : 5, acepta ? 5 : 2, 0, -0.3 * lazo.miedo()));
        interior.mente().ideas.computeIfPresent(interior.oyente(), (quien, idea) -> Math.min(100, idea + 8));
        return acepta ? "acepta" : "duda";
    }

    private static String niega(Asunto asunto, Lazo lazo) {
        Interior interior = asunto.interior();
        Version suya = asunto.version();
        boolean loVio = asunto.vivencia().via() != Vivencia.Via.OIDO && (suya == null || suya.acusa(interior.oyente()));
        if (loVio || suya != null && suya.seguro() >= SEGURO || lazo.confianza() < 0) {
            interior.mover(new Lazo.Cambia(-3, loVio ? -15 : -6, loVio ? -6 : -2, 0));
            return "descubierto";
        }
        // Le cree: deja de culparlo, aunque sea mentira.
        if (suya != null) {
            interior.mente().versiones.put(suya.suceso(), new Version(suya.suceso(), null, suya.grado(), suya.via(), suya.de(), suya.seguro(), suya.saltos(), suya.cuando()));
        }
        interior.mente().vivencias.remove(asunto.vivencia());
        interior.mover(new Lazo.Cambia(4, 2, 0, -0.5 * lazo.miedo()));
        return "cree";
    }
}
