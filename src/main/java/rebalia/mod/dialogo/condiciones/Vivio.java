package rebalia.mod.dialogo.condiciones;

import java.util.List;
import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.dialogo.Menciones;

/** «vivio: golpe»: que el NPC recuerde algo así. Con «quien: jugador», solo si lo hizo el jugador que le habla. */
public record Vivio(String hecho, boolean porElJugador) implements Condicion {
    public static final List<String> QUIENES = List.of("jugador", "cualquiera");

    public static Condicion leer(Lectura lectura) {
        String hecho = lectura.nombre("vivio", Menciones.Tipo.HECHO);
        return new Vivio(hecho, lectura.campos().tiene("quien") && lectura.unoDe("quien", QUIENES).contains("jugador"));
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        var interior = contexto.interior();
        return interior != null && interior.vivio(hecho, porElJugador);
    }
}
