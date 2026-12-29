package rebalia.mod.llamadas;

/** Cómo va la llamada para quien la mira. El orden viaja por la red. */
public enum Fase {
    /** Le están llamando: suena su tono de llamada. */
    ENTRA,
    /** Llamó y nadie contesta todavía. */
    SUENA,
    EN_LLAMADA,
    /** Se acabó. {@link RedDeLlamadas.Estado#dicho} explica por qué. */
    TERMINO
}
