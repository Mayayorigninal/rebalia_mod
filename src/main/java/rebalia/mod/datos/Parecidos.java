package rebalia.mod.datos;

import java.util.Collection;

/** Sugiere el nombre correcto cuando alguien se equivoca por una o dos letras. */
public final class Parecidos {
    private Parecidos() {
    }

    /** « ¿Quisiste decir «agenda»?», o un texto vacío si nada se parece. */
    public static String pista(String escrito, Collection<String> validos) {
        String mejor = null;
        int menor = Math.max(1, escrito.length() / 3) + 1;
        for (String valido : validos) {
            int distancia = distancia(escrito, valido);
            if (distancia < menor) {
                menor = distancia;
                mejor = valido;
            }
        }
        return mejor == null ? "" : ". ¿Quisiste decir «" + mejor + "»?";
    }

    /** Cuántas letras hay que cambiar, poner o quitar para ir de un texto al otro. */
    static int distancia(String a, String b) {
        int[] fila = new int[b.length() + 1];
        for (int j = 0; j < fila.length; j++) {
            fila[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            int diagonal = fila[0];
            fila[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cambio = diagonal + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1);
                diagonal = fila[j];
                fila[j] = Math.min(cambio, Math.min(fila[j], fila[j - 1]) + 1);
            }
        }
        return fila[b.length()];
    }
}
