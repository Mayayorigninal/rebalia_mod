package rebalia.mod.dialogo.condiciones;

import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;

/** «nivel: 10»: que el jugador tenga al menos ese nivel de experiencia. */
public record Nivel(int minimo) implements Condicion {
    public static Condicion leer(Lectura lectura) {
        lectura.campos().textoObligatorio("nivel");
        return new Nivel((int) lectura.campos().numero("nivel", 0, 0, 100_000));
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        return contexto.nivel() >= minimo;
    }
}
