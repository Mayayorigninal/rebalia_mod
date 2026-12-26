package rebalia.mod.cliente.editor;

import java.util.Arrays;
import java.util.List;
import rebalia.mod.apariencia.Prenda;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Campo;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.datos.Hoja;

/** El nombre, el tipo y las etiquetas de una prenda que ya está en el servidor. Su dibujo no se cambia aquí. */
final class DatosDePrenda extends Pestana {
    DatosDePrenda(Editor editor) {
        super(editor);
    }

    @Override
    String nombre() {
        return "Prenda";
    }

    @Override
    void llenar(Panel panel) {
        panel.campo("Nombre", new Campo(hoja().texto("nombre"), "Vestido azul", texto -> escribir(texto, "nombre")));
        panel.campo("Es", opcion("Ropa", "tipo", "ropa", "ropa"), opcion("Pelo", "tipo", "pelo", "ropa"), opcion("Skin", "tipo", "skin", "ropa"));
        panel.campo("Para", opcion("Todos", "genero", Prenda.TODOS, Prenda.TODOS), opcion("Mujer", "genero", "mujer", Prenda.TODOS),
                opcion("Hombre", "genero", "hombre", Prenda.TODOS));
        panel.campo("Etiquetas", new Campo(String.join(", ", hoja().textos("etiquetas")), "fiesta, gala", this::etiquetas));
        panel.nota("Un NPC que en vez de ropa diga una etiqueta usa cualquiera de las que la tengan.");
        panel.campo("Autor", new Campo(hoja().texto("autor"), "Quién la hizo", texto -> escribir(texto, "autor")));
        Prenda suya = editor.prenda();
        if (suya != null) {
            int usos = Prendas.usos(suya);
            panel.campo("La llevan", new Letrero(usos == 1 ? "1 NPC" : usos + " NPCs", 0, Estilo.TENUE));
            panel.campo("Se escribe", new Letrero(suya.comoSeEscribe(), 0, Estilo.TENUE));
        }
        panel.nota("Para cambiar el dibujo, reemplaza el .png en config/rebalia_mod/prendas y usa /rebalia recargar, o sube otra.");
    }

    private Boton opcion(String texto, String campo, String valor, String siFalta) {
        String actual = hoja().texto(campo).isEmpty() ? siFalta : hoja().texto(campo);
        return new Boton(texto, () -> cambiar(hoja -> hoja.escribir(valor, campo))).encendido(actual.equals(valor));
    }

    private void etiquetas(String texto) {
        List<String> suyas = Arrays.stream(texto.split(",")).map(String::strip).filter(una -> !una.isEmpty()).toList();
        editor.cambiar("etiquetas", hoja -> {
            if (suyas.isEmpty()) {
                hoja.quitar("etiquetas");
            } else {
                hoja.poner("[" + String.join(", ", suyas.stream().map(Hoja::citar).toList()) + "]", "etiquetas");
            }
        });
    }
}
