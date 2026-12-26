package rebalia.mod.cliente.editor;

import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.datos.Copias;

/** Cómo estaba el archivo antes de cada cambio, y borrarlo. */
final class Versiones extends Pestana {
    Versiones(Editor editor) {
        super(editor);
    }

    @Override
    String nombre() {
        return "Versiones";
    }

    @Override
    boolean sirveMalEscrito() {
        return true;
    }

    @Override
    void llenar(Panel panel) {
        Documento documento = editor.documento();
        if (documento.existe()) {
            panel.titulo("Cómo estaba antes de cada cambio");
            if (documento.copias().isEmpty()) {
                panel.nota("Todavía no hay ninguna. Cada vez que alguien guarda desde aquí, se queda una copia de lo que había.");
            }
        }
        for (Copias.Copia copia : documento.copias()) {
            panel.agregar(new Letrero(copia.cuando() + ", antes de lo que cambió " + copia.quien(), 0, Estilo.TEXTO),
                    Boton.justo("Ver", () -> Mostrador.pedirCopia(documento.archivo(), copia.nombre())));
        }
        if (documento.existe()) {
            panel.titulo("Borrar");
            String que = editor.esNpc() ? "este NPC" : "este archivo";
            panel.agregar(Boton.justo("Borrar " + que, () -> new Preguntar("Borrar " + que,
                    "Se quita del servidor para todos. Queda una copia en config/rebalia_mod/copias.")
                    .respuesta("Borrar", Estilo.ERROR, editor::borrar).abrir()).color(Estilo.ERROR));
        }
    }
}
