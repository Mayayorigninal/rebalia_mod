package rebalia.mod.dialogo;

/** Qué tiene de malo una frase, para decirlo con un clic. El orden no debe cambiar: viaja por la red como número. */
public enum Motivo {
    PERSONALIDAD("No va con su personalidad"), SITUACION("No va con lo que pasó"), SUENA_A_IA("Suena a IA"), SE_REPITE("Se repite");

    private static final Motivo[] TODOS = values();

    /** Lo que se lee en su botón y en el archivo. */
    public final String texto;

    Motivo(String texto) {
        this.texto = texto;
    }

    /** Null si no existe. */
    public static Motivo conNumero(int numero) {
        return numero >= 0 && numero < TODOS.length ? TODOS[numero] : null;
    }
}
