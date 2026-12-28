package rebalia.mod.dialogo.condiciones;

import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.dialogo.Menciones;
import rebalia.mod.mente.Aprecio;

/**
 * «aprecio: amistad»: lo que el NPC siente por el jugador o, con «por», por otro NPC. Vale también si es algo más fuerte: con
 * «amistad» se cumple el cariño, y con «rencor», el odio.
 *
 * @param por el id de otro NPC, o null
 */
public record Aprecia(Aprecio cuanto, String por) implements Condicion {
    public static Condicion leer(Lectura lectura) {
        var cuales = lectura.unoDe("aprecio", Aprecio.nombres());
        String por = lectura.campos().tiene("por") ? lectura.nombre("por", Menciones.Tipo.NPC) : null;
        Aprecio cual = cuales.isEmpty() ? null : Aprecio.conNombre(cuales.getFirst());
        return new Aprecia(cual == null ? Aprecio.NEUTRAL : cual, por);
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        var interior = contexto.interior();
        return interior != null && cuanto.incluye(por == null ? interior.aprecio() : interior.aprecioPor(por));
    }
}
