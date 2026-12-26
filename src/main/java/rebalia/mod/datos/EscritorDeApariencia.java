package rebalia.mod.datos;

import java.util.List;
import java.util.Locale;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.apariencia.Prenda;

/** Lo contrario de {@link rebalia.mod.apariencia.LectorDeApariencia}: escribe todo en el archivo, sin dejar nada al azar. */
public final class EscritorDeApariencia {
    private static final String CAMPO = "apariencia";

    private EscritorDeApariencia() {
    }

    /** Lo que ya decía de su apariencia se pierde. */
    public static void escribir(Hoja hoja, Apariencia a, Catalogo catalogo) {
        hoja.quitar(CAMPO);
        hoja.escribir(Catalogo.genero(a.mujer()), CAMPO, "genero");
        hoja.escribir(numero(a.estatura()), CAMPO, "estatura");
        hoja.escribir(numero(a.ancho()), CAMPO, "ancho");
        hoja.escribir(a.brazosDelgados() ? "delgados" : "normales", CAMPO, "brazos");
        hoja.escribir(a.andar().nombre(), CAMPO, "andar");
        if (Prenda.esPropia(a.piel())) {
            hoja.escribir(corto(a.piel(), a.mujer(), catalogo), CAMPO, "skin");
            return;
        }
        hoja.poner("{dibujo: " + ultimo(a.piel()) + ", color: \"" + color(a.colorPiel()) + "\"}", CAMPO, "piel");
        hoja.poner("{dibujo: " + ultimo(a.ojos()) + ", color: \"" + color(a.colorOjoDerecho()) + "\"}", CAMPO, "ojos");
        if (a.colorOjoIzquierdo() != a.colorOjoDerecho()) {
            hoja.escribir(color(a.colorOjoIzquierdo()), CAMPO, "ojos", "color_izquierdo");
        }
        // En un hombre, los ojos que no son de ningún género ya se leen un píxel más arriba.
        int altura = a.alturaOjos() + (!a.mujer() && !a.ojos().contains("_") ? 1 : 0);
        if (altura != 0) {
            hoja.escribir(Integer.toString(altura), CAMPO, "ojos", "altura");
        }
        hoja.escribir(corto(a.ropa(), a.mujer(), catalogo), CAMPO, "ropa");
        pelo(hoja, a.pelo(), a.mujer(), catalogo);
        hoja.escribir(color(a.colorPelo()), CAMPO, "pelo", "color");
    }

    /** Cambia su peinado, sin tocar el color. */
    public static void pelo(Hoja hoja, List<String> capas, boolean mujer, Catalogo catalogo) {
        for (String campo : hoja.claves(CAMPO, "pelo")) {
            if (!campo.equals("color")) {
                hoja.quitar(CAMPO, "pelo", campo);
            }
        }
        if (capas.isEmpty()) {
            hoja.escribir("ninguno", CAMPO, "pelo", "peinado");
        } else if (capas.getFirst().startsWith("peinado/") || Prenda.esPropia(capas.getFirst())) {
            hoja.escribir(corto(capas.getFirst(), mujer, catalogo), CAMPO, "pelo", "peinado");
        } else {
            for (String capa : capas) {
                hoja.escribir(ultimo(capa), CAMPO, "pelo", capa.split("/")[1]);
            }
        }
    }

    /** «ropa/mujer/panadero/2» se escribe «panadero/2» si el NPC es mujer. */
    public static String corto(String parte, boolean mujer, Catalogo catalogo) {
        if (Prenda.esPropia(parte)) {
            return Prenda.PROPIA + Prenda.id(parte);
        }
        String sinTipo = parte.substring(parte.indexOf('/') + 1);
        String tipo = parte.substring(0, parte.indexOf('/') + 1);
        String suyo = Catalogo.genero(mujer) + "/";
        if (sinTipo.startsWith(suyo)) {
            return sinTipo.substring(suyo.length());
        }
        String deTodos = "unisex/";
        String corto = sinTipo.startsWith(deTodos) ? sinTipo.substring(deTodos.length()) : sinTipo;
        // Si hay otra que se llama igual y es de su género, esa ganaría.
        return catalogo.existe(tipo + suyo + corto) ? sinTipo : corto;
    }

    public static String ultimo(String parte) {
        return parte.substring(parte.lastIndexOf('/') + 1);
    }

    private static String color(int color) {
        return String.format("#%06x", color & 0xffffff);
    }

    private static String numero(double valor) {
        return String.format(Locale.ROOT, "%.3f", valor).replaceAll("\\.?0+$", "");
    }
}
