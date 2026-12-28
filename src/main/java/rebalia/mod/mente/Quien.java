package rebalia.mod.mente;

/** Lo que hace falta para hablar de alguien, aunque ya no esté. */
public record Quien(String nombre, boolean mujer) {
    static final Quien ALGUIEN = new Quien("alguien", false);

    /** Entre vecinos no se dicen el apellido. */
    public String primero() {
        int corte = nombre.indexOf(' ');
        return corte < 0 ? nombre : nombre.substring(0, corte);
    }
}
