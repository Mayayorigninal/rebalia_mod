package rebalia.mod.dialogo.condiciones;

import java.util.List;
import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.mente.Rasgo;

/** «caracter: genio»: que el NPC tenga mucho de ese rasgo o, con «cuanto: poco», muy poco. */
public record EsDeCaracter(Rasgo rasgo, boolean alto) implements Condicion {
    public static final List<String> CUANTOS = List.of("mucho", "poco");

    public static Condicion leer(Lectura lectura) {
        var cuales = lectura.unoDe("caracter", Rasgo.nombres());
        boolean poco = lectura.campos().tiene("cuanto") && lectura.unoDe("cuanto", CUANTOS).contains("poco");
        return new EsDeCaracter(cuales.isEmpty() ? null : Rasgo.conNombre(cuales.getFirst()), !poco);
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        var interior = contexto.interior();
        return interior != null && rasgo != null && (alto ? interior.mente().caracter().alto(rasgo) : interior.mente().caracter().bajo(rasgo));
    }
}
