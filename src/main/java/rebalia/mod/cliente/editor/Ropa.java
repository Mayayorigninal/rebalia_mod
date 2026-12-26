package rebalia.mod.cliente.editor;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.apariencia.Prenda;
import rebalia.mod.cliente.piezas.Boton;

/** La galería de ropa, puesta en el NPC que se edita. */
final class Ropa extends Vestidor {
    private static final String TODA = "";
    private String oficio = TODA;
    private boolean delOtroGenero;

    Ropa(Editor editor) {
        super(editor);
    }

    @Override
    String nombre() {
        return "Ropa";
    }

    @Override
    void llenar(Panel panel) {
        Apariencia actual = sinSkin();
        avisarDeLaSkin(panel);
        List<Escoger.Opcion> oficios = Listas.con(List.of(new Escoger.Opcion(TODA, "Toda la ropa", "")),
                Listas.simples(List.copyOf(catalogo().oficios())));
        List<String> prendas = prendas(actual.mujer());
        panel.agregar(Selector.entre("Ropa de qué oficio", oficio, oficios, elegido -> {
            oficio = elegido;
            editor.rearmar();
        }), Boton.justo("De todos", () -> {
            delOtroGenero = !delOtroGenero;
            editor.rearmar();
        }).encendido(delOtroGenero).ayuda("También la ropa del otro género"),
                Boton.justo("Al azar", () -> poner(prendas.get(RandomGenerator.getDefault().nextInt(prendas.size())))), alAzar("ropa"));
        Prendas.llenar(panel, Galeria.Encuadre.ENTERO, Prendas.hay(List.of(Prenda.Tipo.ROPA, Prenda.Tipo.SKIN), actual.mujer(), delOtroGenero, oficio),
                hoja().tiene(ruta("skin")) ? actual().piel() : actual.ropa(), una -> con(actual, una.parte(), una.tipo(), una.delgada()),
                una -> cambiar(hoja -> ponerse(hoja, una.comoSeEscribe(), una.tipo(), actual.mujer())));
        panel.titulo("Del mod");
        panel.agregar(new Galeria<>(panel, Galeria.Encuadre.ENTERO, prendas, actual.ropa(), actual::conRopa,
                prenda -> corto(prenda, actual.mujer()), this::poner));
    }

    private void poner(String prenda) {
        boolean mujer = actual().mujer();
        cambiar(hoja -> ponerse(hoja, corto(prenda, mujer), Prenda.Tipo.ROPA, mujer));
    }

    private List<String> prendas(boolean mujer) {
        List<String> todas = new ArrayList<>();
        List<String> carpetas = new ArrayList<>(List.of(Catalogo.genero(mujer), "unisex"));
        if (delOtroGenero) {
            carpetas.add(Catalogo.genero(!mujer));
        }
        for (String uno : oficio.equals(TODA) ? catalogo().oficios() : List.of(oficio)) {
            carpetas.forEach(carpeta -> todas.addAll(catalogo().en("ropa/" + carpeta + "/" + uno)));
        }
        return todas;
    }
}
