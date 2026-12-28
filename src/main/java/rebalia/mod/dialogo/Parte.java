package rebalia.mod.dialogo;

/**
 * Un pedazo de lo que se lee en una charla o en el historial, y qué tanto se le puede creer.
 *
 * @param objeto si termina con el nombre de un objeto, cuál, escrito como en /give; si no, ""
 */
public record Parte(Clase clase, String texto, String objeto) {
    public enum Clase {
        /** Lo dice alguien, de lo que vio, hizo o siente. */
        DICHO,
        /** Lo dice alguien, pero se lo contaron. Nunca se avisa si es cierto: ni quien lo cuenta lo sabe. */
        RUMOR,
        /** No lo dice nadie: pasó de verdad. */
        EVENTO
    }

    public static Parte dicho(String texto) {
        return new Parte(Clase.DICHO, texto, "");
    }

    public static Parte evento(String texto, String objeto) {
        return new Parte(Clase.EVENTO, texto, objeto);
    }
}
