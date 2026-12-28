package rebalia.mod.mente;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Lo que alguien puede hacer ante un peligro. */
public enum Reaccion {
    HUIR("huye"), PEDIR_AYUDA("va por ayuda"), PELEAR("pelea"), EXIGIR("exige que pare"), REFUGIARSE("corre a su casa"), RETROCEDER("retrocede"),
    SUPLICAR("suplica"), ESCONDERSE("se agacha"), REAGRUPARSE("se junta con otro que pelea"), LLAMAR("llama a los demás y pelea"), PERSEGUIR("lo persigue"),
    VOLVER("vuelve a lo suyo"), ATENDER("atiende al herido"), INVESTIGAR("va a ver qué fue"), CUIDAR_SU_PUESTO("cuida su puesto");

    private final String frase;

    Reaccion(String frase) {
        this.frase = frase;
    }

    public String nombre() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Para quien administra. */
    public String frase() {
        return frase;
    }

    static List<String> nombres() {
        return Arrays.stream(values()).map(Reaccion::nombre).toList();
    }
}
