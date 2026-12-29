package rebalia.mod.llamadas;

/** Qué enseña la cámara. El orden viaja por la red. */
public enum Video {
    APAGADO,
    /** No viaja imagen: cada computadora dibuja al personaje del otro con su {@link RedDeLlamadas.Pose} y su filtro. */
    LIGERO,
    /** La imagen del mundo, en {@link RedDeLlamadas.Cuadro}. */
    REAL
}
