package rebalia.mod.apariencia;

import java.util.Arrays;
import java.util.List;

/**
 * Ropa, un peinado o una skin completa que alguien puso en prendas/, y no viene con el mod.
 *
 * @param archivo   el .yml que la describe, aunque todavía no exista y solo esté su dibujo
 * @param genero    «mujer», «hombre» o «todos»
 * @param etiquetas palabras para buscarla. Un NPC también puede pedir su ropa por una etiqueta
 * @param autor     quién la hizo o la subió, o ""
 * @param huella    cambia cuando cambia el dibujo, así los jugadores saben que deben volver a pedirlo
 * @param delgada   si está dibujada para brazos de tres píxeles
 */
public record Prenda(String id, String archivo, String nombre, Tipo tipo, String genero, List<String> etiquetas, String autor,
                     String huella, boolean delgada) {
    /** Con esto empieza el nombre de una parte que no viene en el mod. */
    public static final String PROPIA = "propia/";
    public static final String TODOS = "todos";
    /** Cuántos píxeles mide cada lado de su dibujo. */
    public static final int LADO = 64;

    /** El orden no debe cambiar: viaja por la red como número. */
    public enum Tipo {
        ROPA("ropa"), PELO("pelo"), SKIN("skin");

        private final String nombre;

        Tipo(String nombre) {
            this.nombre = nombre;
        }

        public String nombre() {
            return nombre;
        }

        /** Null si no hay ninguno que se llame así. */
        public static Tipo conNombre(String nombre) {
            return Arrays.stream(values()).filter(uno -> uno.nombre.equals(nombre)).findFirst().orElse(null);
        }
    }

    public Prenda {
        etiquetas = List.copyOf(etiquetas);
    }

    /** El nombre que lleva en una {@link Apariencia}, con la huella de su dibujo. */
    public String parte() {
        return PROPIA + id + "/" + huella;
    }

    /** Como se escribe en el archivo de un NPC. */
    public String comoSeEscribe() {
        return PROPIA + id;
    }

    public boolean es(boolean mujer) {
        return genero.equals(TODOS) || genero.equals(Catalogo.genero(mujer));
    }

    public static boolean esPropia(String parte) {
        return parte.startsWith(PROPIA);
    }

    /** «vestido_azul», de «propia/vestido_azul» o de «propia/vestido_azul/3f2a9c1b». */
    public static String id(String parte) {
        String sinTipo = parte.substring(PROPIA.length());
        int corte = sinTipo.indexOf('/');
        return corte < 0 ? sinTipo : sinTipo.substring(0, corte);
    }
}
