package rebalia.mod.dialogo.condiciones;

import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;

/** «etiqueta: vip»: la que se pone con el comando /tag. Sirve para hablar con otros mods. */
public record Etiqueta(String nombre) implements Condicion {
    public static Condicion leer(Lectura lectura) {
        return new Etiqueta(lectura.campos().textoObligatorio("etiqueta"));
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        return contexto.tieneEtiqueta(nombre);
    }
}
