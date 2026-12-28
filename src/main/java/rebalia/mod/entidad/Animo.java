package rebalia.mod.entidad;

/** Qué le pasa a un NPC fuera de su rutina. El orden no debe cambiar: viaja por la red como número. */
public enum Animo {
    TRANQUILO(""), PELEA("peleando"), HUYE("huyendo"), SE_ESCONDE("muerto de miedo"), AVISA("buscando ayuda"), ACUDE("corriendo a ayudar"), SUPLICA("pidiendo piedad");

    private static final Animo[] TODOS = values();

    /** Lo que se lee bajo su nombre. */
    final String haciendo;

    Animo(String haciendo) {
        this.haciendo = haciendo;
    }

    static Animo conNumero(int numero) {
        return numero >= 0 && numero < TODOS.length ? TODOS[numero] : TRANQUILO;
    }
}
