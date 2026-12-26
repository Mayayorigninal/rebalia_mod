package rebalia.mod.cliente.editor;

import java.util.List;
import java.util.function.DoubleConsumer;
import java.util.random.RandomGenerator;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.datos.Hoja;
import rebalia.mod.datos.VistaPrevia;

/** Lo que comparten las pestañas de cuerpo, ropa y pelo: escribir en «apariencia» del modo más corto que se entienda. */
abstract class Vestidor extends Pestana {
    static final String APARIENCIA = "apariencia";
    static final Catalogo CATALOGO = Catalogo.incluido();

    Vestidor(Editor editor) {
        super(editor);
    }

    Apariencia actual() {
        return editor.apariencia();
    }

    /** Con ropa sin capucha ni sombrero, para que se vea bien la cabeza. */
    Apariencia sinSombrero() {
        return actual().conRopa("ropa/unisex/civil/0");
    }

    static Object[] ruta(Object... campo) {
        return mas(new Object[] {APARIENCIA}, campo);
    }

    /** Un número que se desliza, con un botón para volver a dejarlo al azar. */
    void deslizador(Panel panel, String nombre, double valor, double minimo, double maximo, double paso, Object... campo) {
        deslizador(panel, nombre, valor, minimo, maximo, paso, nuevo -> escribir(Deslizador.escrito(nuevo), ruta(campo)), campo);
    }

    void deslizador(Panel panel, String nombre, double valor, double minimo, double maximo, double paso, DoubleConsumer alCambiar,
                    Object... campo) {
        panel.campo(nombre, new Deslizador(valor, minimo, maximo, paso, alCambiar), alAzar(campo));
    }

    /** Quita ese campo, para que se vuelva a decidir solo. Está apagado si el archivo no lo dice. */
    Boton alAzar(Object... campo) {
        return Boton.justo("×", () -> cambiar(hoja -> hoja.quitar(ruta(campo))))
                .ayuda("Quitarlo del archivo, para que lo decida el azar. Para este id siempre sale lo mismo").activo(hoja().tiene(ruta(campo)));
    }

    void color(Panel panel, String nombre, int valor, List<Integer> sugeridos, Object... campo) {
        String antes = hoja().enUnaLinea(ruta(campo));
        panel.campo(nombre, new BotonDeColor(nombre, valor, sugeridos, nuevo -> escribir(EscogerColor.escrito(nuevo), ruta(campo)), () -> {
            if (antes.isEmpty()) {
                cambiar(hoja -> hoja.quitar(ruta(campo)));
            } else {
                cambiar(hoja -> hoja.poner(antes, ruta(campo)));
            }
        }), alAzar(campo));
    }

    // ---- Nombres cortos ----

    static String ultimo(String parte) {
        return parte.substring(parte.lastIndexOf('/') + 1);
    }

    /** «ropa/mujer/panadero/2» se escribe «panadero/2» si el NPC es mujer. */
    static String corto(String parte, boolean mujer) {
        String sinTipo = parte.substring(parte.indexOf('/') + 1);
        String tipo = parte.substring(0, parte.indexOf('/') + 1);
        String suyo = Catalogo.genero(mujer) + "/";
        if (sinTipo.startsWith(suyo)) {
            return sinTipo.substring(suyo.length());
        }
        String deTodos = "unisex/";
        String corto = sinTipo.startsWith(deTodos) ? sinTipo.substring(deTodos.length()) : sinTipo;
        // Si hay otra que se llama igual y es de su género, esa ganaría.
        return CATALOGO.existe(tipo + suyo + corto) ? sinTipo : corto;
    }

    static void ponerPelo(Hoja hoja, List<String> capas, boolean mujer) {
        for (String campo : hoja.claves(ruta("pelo"))) {
            if (!campo.equals("color")) {
                hoja.quitar(ruta("pelo", campo));
            }
        }
        if (capas.isEmpty()) {
            hoja.escribir("ninguno", ruta("pelo", "peinado"));
        } else if (capas.getFirst().startsWith("peinado/")) {
            hoja.escribir(corto(capas.getFirst(), mujer), ruta("pelo", "peinado"));
        } else {
            for (String capa : capas) {
                hoja.escribir(ultimo(capa), ruta("pelo", capa.split("/")[1]));
            }
        }
    }

    /** Otra persona cualquiera, del mismo género y con la misma ropa. */
    void otraPersona() {
        Apariencia antes = actual();
        String quien = "azar_" + RandomGenerator.getDefault().nextInt(1_000_000);
        var hojaFalsa = new Hoja("apariencia: {genero: " + Catalogo.genero(antes.mujer()) + "}");
        Apariencia nueva = VistaPrevia.de("npcs/" + quien + ".yml", hojaFalsa);
        cambiar(hoja -> {
            hoja.escribir(Catalogo.genero(antes.mujer()), ruta("genero"));
            hoja.escribir(Deslizador.escrito(nueva.estatura()), ruta("estatura"));
            hoja.escribir(Deslizador.escrito(nueva.ancho()), ruta("ancho"));
            double[] tono = CATALOGO.tonoDePiel(nueva.colorPiel());
            hoja.poner("{dibujo: " + ultimo(nueva.piel()) + ", oscuro: " + Deslizador.escrito(tono[0]) + ", rojizo: "
                    + Deslizador.escrito(tono[1]) + "}", ruta("piel"));
            hoja.poner("{dibujo: " + ultimo(nueva.ojos()) + ", color: \"" + EscogerColor.escrito(nueva.colorOjoDerecho()) + "\"}",
                    ruta("ojos"));
            hoja.escribir(corto(antes.ropa(), antes.mujer()), ruta("ropa"));
            ponerPelo(hoja, nueva.pelo(), antes.mujer());
            hoja.escribir(EscogerColor.escrito(nueva.colorPelo()), ruta("pelo", "color"));
        });
    }
}
