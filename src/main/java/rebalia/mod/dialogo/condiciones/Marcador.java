package rebalia.mod.dialogo.condiciones;

import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;

/** «marcador: puntos», con «minimo» o «maximo»: los del comando /scoreboard. */
public record Marcador(String nombre, double minimo, double maximo) implements Condicion {
    public static Condicion leer(Lectura lectura) {
        if (!lectura.campos().tiene("minimo") && !lectura.campos().tiene("maximo")) {
            lectura.campos().error(lectura.campos().linea("marcador"), "a «marcador» le falta «minimo», «maximo» o los dos");
        }
        return new Marcador(lectura.campos().textoObligatorio("marcador"),
                lectura.campos().numero("minimo", Double.NaN, Integer.MIN_VALUE, Integer.MAX_VALUE),
                lectura.campos().numero("maximo", Double.NaN, Integer.MIN_VALUE, Integer.MAX_VALUE));
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        int puntos = contexto.puntos(nombre);
        return !(puntos < minimo) && !(puntos > maximo);
    }
}
