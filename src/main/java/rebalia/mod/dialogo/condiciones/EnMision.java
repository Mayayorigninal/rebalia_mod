package rebalia.mod.dialogo.condiciones;

import java.util.List;
import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Espera;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.dialogo.Misiones;
import rebalia.mod.dialogo.Misiones.Estado;
import rebalia.mod.dialogo.Recuerdo;

/**
 * «mision: clave»: que el jugador la tenga activa. Con «estado» se pregunta por otro, o por varios; con «hace», que
 * lleve así ese tiempo.
 */
public record EnMision(String mision, List<String> estados, Espera hace) implements Condicion {
    public static Condicion leer(Lectura lectura) {
        String mision = lectura.mision("mision");
        List<String> estados = lectura.campos().tiene("estado") ? lectura.unoDe("estado", Estado.nombres())
                : List.of(Estado.ACTIVA.nombre());
        if (lectura.campos().tiene("hace") && estados.contains(Estado.SIN_EMPEZAR.nombre())) {
            lectura.campos().error(lectura.campos().linea("hace"), "«hace» no sirve con «sin_empezar»: no hay desde cuándo contar");
        }
        return new EnMision(mision, estados, lectura.espera("hace"));
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        if (!estados.contains(Misiones.estado(contexto.memoria(), mision).nombre())) {
            return false;
        }
        Recuerdo desde = Misiones.buscar(contexto.memoria(), mision);
        return hace == null || desde != null && hace.yaPaso(desde.cuando(), contexto.ahora());
    }
}
