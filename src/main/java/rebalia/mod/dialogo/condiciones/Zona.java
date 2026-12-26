package rebalia.mod.dialogo.condiciones;

import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.dialogo.Menciones;

/** «zona: plaza», con «radio»: que el jugador esté cerca de ese punto del mapa. */
public record Zona(String punto, double radio) implements Condicion {
    public static Condicion leer(Lectura lectura) {
        return new Zona(lectura.nombre("zona", Menciones.Tipo.PUNTO), lectura.campos().numero("radio", 8, 1, 512));
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        return contexto.estaCerca(punto, radio);
    }
}
