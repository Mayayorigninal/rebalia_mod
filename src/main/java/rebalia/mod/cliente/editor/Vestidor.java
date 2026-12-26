package rebalia.mod.cliente.editor;

import java.util.List;
import java.util.function.DoubleConsumer;
import java.util.random.RandomGenerator;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.apariencia.Prenda;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.datos.EscritorDeApariencia;
import rebalia.mod.datos.Hoja;
import rebalia.mod.datos.VistaPrevia;

/** Lo que comparten las pestañas de cuerpo, ropa y pelo: escribir en «apariencia» del modo más corto que se entienda. */
abstract class Vestidor extends Pestana {
    static final String APARIENCIA = "apariencia";

    Vestidor(Editor editor) {
        super(editor);
    }

    static Catalogo catalogo() {
        return Mostrador.catalogo();
    }

    Apariencia actual() {
        return editor.apariencia();
    }

    /** Con ropa sin capucha ni sombrero, para que se vea bien la cabeza. */
    Apariencia sinSombrero() {
        return sinSkin().conRopa("ropa/unisex/civil/0");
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
        return EscritorDeApariencia.ultimo(parte);
    }

    static String corto(String parte, boolean mujer) {
        return EscritorDeApariencia.corto(parte, mujer, catalogo());
    }

    /** Otra persona cualquiera, del mismo género y con la misma ropa. */
    void otraPersona() {
        Apariencia antes = sinSkin();
        String quien = "azar_" + RandomGenerator.getDefault().nextInt(1_000_000);
        var hojaFalsa = new Hoja("apariencia: {genero: " + Catalogo.genero(antes.mujer()) + "}");
        Apariencia nueva = VistaPrevia.de("npcs/" + quien + ".yml", hojaFalsa, catalogo()).conRopa(antes.ropa()).conAndar(antes.andar());
        cambiar(hoja -> EscritorDeApariencia.escribir(hoja, nueva, catalogo()));
    }

    // ---- Lo que sube la gente ----

    /** Lo que se ve si se quita la skin completa. */
    Apariencia sinSkin() {
        if (!Prenda.esPropia(actual().piel())) {
            return actual();
        }
        var otra = new Hoja(hoja().texto());
        otra.quitar(ruta("skin"));
        return VistaPrevia.de(editor.documento().archivo(), otra, catalogo());
    }

    /** Si lleva una skin completa, avisa que esta pestaña no se nota y da un botón para quitarla. */
    void avisarDeLaSkin(Panel panel) {
        if (hoja().tiene(ruta("skin"))) {
            panel.agregar(new Letrero("Lleva una skin completa, que tapa lo demás", 0, Estilo.DORADO),
                    Boton.justo("Quitarla", () -> cambiar(hoja -> hoja.quitar(ruta("skin")))));
        }
    }

    /** La misma persona con esa prenda, para verla en una galería. */
    static Apariencia con(Apariencia quien, String parte, Prenda.Tipo tipo, boolean delgada) {
        return switch (tipo) {
            case ROPA -> quien.conRopa(parte);
            case PELO -> quien.conPelo(List.of(parte));
            case SKIN -> quien.conSkin(parte, delgada);
        };
    }

    static void ponerse(Hoja hoja, String comoSeEscribe, Prenda.Tipo tipo, boolean mujer) {
        if (tipo == Prenda.Tipo.SKIN) {
            hoja.escribir(comoSeEscribe, ruta("skin"));
            return;
        }
        hoja.quitar(ruta("skin"));
        if (tipo == Prenda.Tipo.ROPA) {
            hoja.escribir(comoSeEscribe, ruta("ropa"));
        } else {
            EscritorDeApariencia.pelo(hoja, List.of(comoSeEscribe), mujer, catalogo());
        }
    }

    /** Alguien cualquiera con esa prenda. Con «parte» en null, sin ella. */
    static Apariencia probando(String parte, Prenda.Tipo tipo, boolean delgada, boolean mujer) {
        Apariencia alguien = VistaPrevia.de("npcs/maniqui.yml",
                new Hoja("apariencia: {genero: " + Catalogo.genero(mujer) + ", ropa: civil}"), catalogo());
        return parte == null ? alguien : con(alguien, parte, tipo, delgada);
    }
}
