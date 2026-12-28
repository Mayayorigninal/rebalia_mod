package rebalia.mod.mente;

/** Para qué deja alguien su agenda un rato. El orden no debe cambiar: se guarda como número. */
public enum Proposito {
    VISITA("visitando a %s"), DISCULPA("buscando a %s para disculparse"), RECLAMO("reclamándole algo a %s"), CONSUELO("desahogándose con %s"),
    ENCERRARSE("sin ganas de ver a nadie"), CALMA("buscando un rato de calma"), NOVEDAD("dando una vuelta"), REZO("rezando");

    private final String motivo;

    Proposito(String motivo) {
        this.motivo = motivo;
    }

    /** Lo que se lee bajo su nombre. */
    String motivo(String aQuien) {
        return motivo.formatted(aQuien);
    }

    /** Si es algo que se propuso y por lo que vuelve a intentar. */
    boolean esMeta() {
        return this == DISCULPA || this == RECLAMO;
    }
}
