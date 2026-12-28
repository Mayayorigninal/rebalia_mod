package rebalia.mod.dialogo;

import java.util.ArrayList;
import java.util.List;

import rebalia.mod.datos.Campos;
import rebalia.mod.datos.Nodo;

/** Lee los archivos de correcciones/, que casi siempre escribió el juego. */
public final class LectorDeCorrecciones {
    public static final String CARPETA = "correcciones";
    /** Donde se guarda lo que se corrige desde el juego. */
    public static final String ARCHIVO = CARPETA + "/frases.yml";

    private LectorDeCorrecciones() {
    }

    public static List<Correccion> leer(Campos campos) {
        List<Correccion> todas = new ArrayList<>();
        Nodo lista = campos.nodo(CARPETA);
        if (lista == null || !lista.esLista()) {
            campos.error(campos.linea(), "un archivo de correcciones/ lleva «correcciones:» y debajo una lista. Para no tener ninguna, borra el archivo");
        } else {
            for (Nodo una : lista.lista()) {
                Correccion leida = una(campos.de(una));
                if (leida != null) {
                    todas.add(leida);
                }
            }
        }
        campos.cerrar();
        return todas;
    }

    private static Correccion una(Campos una) {
        var origen = new Origen(una.texto("archivo", ""), una.texto("m", ""), una.texto("c", ""));
        String antes = una.textoObligatorio("antes");
        String ahora = una.texto("ahora", null);
        boolean noMeGusta = una.siNo("no_me_gusta", false);
        String quien = una.texto("quien", "");
        una.cerrar();
        if (antes.isEmpty()) {
            return null;
        }
        if (origen.donde().isEmpty()) {
            una.error(una.linea(), "a esta corrección le falta de qué frase es: «c» con su código, «m» con su momento o «archivo»");
            return null;
        }
        if (ahora == null && !noMeGusta) {
            una.error(una.linea(), "a esta corrección le falta «ahora», lo que debe decir, o «no_me_gusta: sí»");
            return null;
        }
        try {
            return new Correccion(origen, antes, ahora == null ? null : Correccion.limpiar(origen, antes, ahora), noMeGusta, quien);
        } catch (IllegalArgumentException noSirve) {
            una.error(una.linea("ahora"), noSirve.getMessage());
            return null;
        }
    }
}
