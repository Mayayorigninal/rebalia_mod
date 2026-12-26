package rebalia.mod.cliente.editor;

import java.util.Arrays;
import java.util.List;
import rebalia.mod.apariencia.Andar;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.apariencia.LectorDeApariencia;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Campo;
import rebalia.mod.datos.EscritorDeApariencia;

/** Género, medidas, piel y ojos. */
final class Cuerpo extends Vestidor {
    Cuerpo(Editor editor) {
        super(editor);
    }

    @Override
    String nombre() {
        return "Cuerpo";
    }

    @Override
    void llenar(Panel panel) {
        Apariencia actual = actual();
        var usar = new Boton("Usar guardada", () -> Guardadas.escoger(otra ->
                cambiar(hoja -> EscritorDeApariencia.escribir(hoja, otra, catalogo()))));
        var exportar = new Boton("Exportar skin", () -> Guardadas.exportar(actual(), editor.documento().id()))
                .ayuda("Un PNG que cualquier jugador se puede poner");
        if (editor.esNpc()) {
            panel.agregar(new Boton("Guardar esta", () -> Guardadas.guardar(actual(), hoja().texto("nombre")))
                    .ayuda("Para usarla en otros NPCs"), usar, exportar);
        } else {
            panel.campo("Nombre", new Campo(hoja().texto("nombre"), "Guardia real", texto -> escribir(texto, "nombre")));
            panel.agregar(usar, exportar);
        }
        avisarDeLaSkin(panel);
        panel.campo("Género", genero("Mujer", true), genero("Hombre", false), alAzar("genero"));
        panel.campo("", new Boton("Otra persona al azar", this::otraPersona)
                .ayuda("Cambia todo menos el género y la ropa. Tócalo hasta que te guste; Ctrl + Z regresa a la anterior"));
        deslizador(panel, "Estatura", actual.estatura(), 0.5, 1.3, 0.01, "estatura");
        panel.nota("Un niño mide cerca de 0.65.");
        deslizador(panel, "Ancho", actual.ancho(), 0.7, 1.4, 0.01, "ancho");
        panel.campo("Brazos", brazos("Delgados", true), brazos("Normales", false), alAzar("brazos"));
        panel.campo("Camina", Selector.entre("Cómo camina", actual.andar().nombre(), Listas.simples(Andar.nombres()),
                elegido -> poner(elegido, ruta("andar"))), alAzar("andar"));

        panel.titulo("Piel");
        // Sin pelo, para que no tape la cara.
        Apariencia pelon = sinSombrero().conPelo(List.of());
        String carpeta = "piel/" + Catalogo.genero(actual.mujer());
        panel.agregar(new Galeria<>(panel, Galeria.Encuadre.CARA, catalogo().en(carpeta), actual.piel(), pelon::conPiel,
                Vestidor::ultimo, piel -> cambiar(hoja -> hoja.escribir(ultimo(piel), ruta("piel", "dibujo")))));
        double[] tono = catalogo().tonoDePiel(actual.colorPiel());
        for (int i = 0; i < 2; i++) {
            String campo = i == 0 ? "oscuro" : "rojizo";
            deslizador(panel, i == 0 ? "Oscuro" : "Rojizo", tono[i], 0, 1, 0.01, nuevo -> editor.cambiar("piel/" + campo, hoja -> {
                // El color exacto manda sobre estos dos.
                hoja.quitar(ruta("piel", "color"));
                hoja.escribir(Deslizador.escrito(nuevo), ruta("piel", campo));
            }), "piel", campo);
        }
        color(panel, "Color exacto", actual.colorPiel(), List.of(0xf2d3b3, 0xe0ac7d, 0xc68642, 0x8d5524, 0x5c3a21, 0x8fae7a, 0x7d9bc2, 0xb0a0c8,
                0xc2c2c2, 0xd98a8a), "piel", "color");

        panel.titulo("Ojos");
        List<String> ojos = catalogo().en("ojos").stream().filter(uno -> !uno.endsWith("/cerrados")).toList();
        panel.agregar(new Galeria<>(panel, Galeria.Encuadre.CARA, ojos, actual.ojos(), pelon::conOjos, Vestidor::ultimo,
                uno -> cambiar(hoja -> hoja.escribir(ultimo(uno), ruta("ojos", "dibujo")))));
        List<Integer> naturales = Arrays.stream(LectorDeApariencia.OJOS_NATURALES).boxed().toList();
        color(panel, "Color", actual.colorOjoDerecho(), naturales, "ojos", "color");
        color(panel, "Ojo izquierdo", actual.colorOjoIzquierdo(), naturales, "ojos", "color_izquierdo");
        String altura = hoja().texto(ruta("ojos", "altura"));
        deslizador(panel, "Altura", altura.matches("-?\\d+") ? Integer.parseInt(altura) : 0, -3, 2, 1, "ojos", "altura");
        panel.nota("La altura baja los ojos; con un número negativo, los sube.");
    }

    private Boton genero(String texto, boolean mujer) {
        return new Boton(texto, () -> cambiar(hoja -> hoja.escribir(Catalogo.genero(mujer), ruta("genero"))))
                .encendido(actual().mujer() == mujer);
    }

    private Boton brazos(String texto, boolean delgados) {
        return new Boton(texto, () -> cambiar(hoja -> hoja.escribir(delgados ? "delgados" : "normales", ruta("brazos"))))
                .encendido(actual().brazosDelgados() == delgados);
    }
}
