package rebalia.mod.dialogo.condiciones;

import java.util.ArrayList;
import java.util.List;
import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.mente.Emocion;

/**
 * «siente: tristeza», o varias en una lista: lo que más siente el NPC en ese momento. También «algo», cualquier emoción, y
 * «crisis», que ya no puede más. Quien no tiene mente no siente nada.
 */
public record Siente(List<String> cuales) implements Condicion {
    private static final String ALGO = "algo";
    private static final String CRISIS = "crisis";

    /** Todo lo que se puede escribir. */
    public static List<String> valores() {
        List<String> todas = new ArrayList<>(Emocion.nombres());
        todas.add(ALGO);
        todas.add(CRISIS);
        return todas;
    }

    public static Condicion leer(Lectura lectura) {
        return new Siente(lectura.unoDe("siente", valores()));
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        var interior = contexto.interior();
        if (interior == null) {
            return false;
        }
        var siente = interior.sentimiento();
        return siente != null && (cuales.contains(ALGO) || cuales.stream().anyMatch(siente.emocion()::es))
                || cuales.contains(CRISIS) && interior.mente().estaEnCrisis();
    }

    @Override
    public int peso() {
        return cuales.contains(ALGO) ? 1 : 2;
    }
}
