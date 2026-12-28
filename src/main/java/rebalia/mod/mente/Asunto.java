package rebalia.mod.mente;

import java.util.Comparator;

/** Algo importante que hizo un jugador y que alguien quiere hablar con él. Se habla una sola vez. */
public record Asunto(Interior interior, Vivencia vivencia, Hecho hecho) {
    /** Qué tan grave o qué tan bueno debe ser para sacar el tema, de 0 a 1. Lo bueno se agradece en el momento. */
    private static final double DE_LO_MALO = 0.3;
    private static final double DE_LO_BUENO = 0.5;

    /** Lo que tiene pendiente con quien le habla, o null. */
    static Asunto pendiente(Interior interior) {
        Mente suya = interior.mente();
        var pueblo = interior.pueblo();
        LoDicho dicho = suya.dicho.get(interior.oyente());
        return suya.vivencias.stream().filter(una -> interior.oyente().equals(una.quien()) && (dicho == null || una.cuando() > dicho.hablado))
                .filter(una -> suya.intensidad(una, pueblo.calendario()) >= Mente.SE_SIENTE)
                .max(Comparator.comparingDouble(una -> suya.intensidad(una, pueblo.calendario())))
                .map(una -> new Asunto(interior, una, pueblo.hechos().get(una.hecho())))
                .filter(una -> una.hecho != null && (una.hecho.dano() >= DE_LO_MALO || una.hecho.dano() <= -DE_LO_BUENO)).orElse(null);
    }

    /** Ya salió el tema. */
    public void hablado() {
        LoDicho dicho = interior.mente().dicho(interior.oyente());
        dicho.hablado = Math.max(dicho.hablado, vivencia.cuando());
    }

    public boolean fueMalo() {
        return hecho.dano() > 0;
    }

    public Papel papel() {
        return Papel.de(interior.mente(), vivencia, hecho, interior.pueblo().sucesos.get(vivencia.suceso()), interior.pueblo().calendario());
    }

    /** Qué tan exagerado lo cree, de 0 a 3. */
    public int grado() {
        Version suya = version();
        return suya == null ? 1 : suya.grado();
    }

    Version version() {
        return interior.mente().versiones.get(vivencia.suceso());
    }

    /** Solo su nombre, sin «mi hermana»: también lo dice el jugador. */
    public String victima() {
        return vivencia.victima() == null ? null : interior.pueblo().quien(vivencia.victima()).primero();
    }

    /** «le pegaste a Tomás», o «me pegaste» si fue a esta persona. */
    public String cuento() {
        return interior.porque(vivencia);
    }
}
