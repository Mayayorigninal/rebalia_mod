package rebalia.mod.cliente.editor;

import java.util.List;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.datos.Problema;

/** El archivo tal cual, para lo que no tiene su botón. */
final class TextoDelArchivo extends Pestana {
    TextoDelArchivo(Editor editor) {
        super(editor);
    }

    @Override
    String nombre() {
        return "Texto";
    }

    @Override
    boolean sirveMalEscrito() {
        return true;
    }

    @Override
    void llenar(Panel panel) {
        Documento documento = editor.documento();
        List<Problema> suyos = documento.problemas().stream().filter(uno -> uno.archivo().equals(documento.archivo())).toList();
        if (!suyos.isEmpty()) {
            Problema primero = suyos.getFirst();
            panel.agregar(Letrero.largo((primero.linea() > 0 ? "Línea " + primero.linea() + ": " : "") + primero.mensaje(),
                    panel.libre(), primero.grave() ? Estilo.ERROR : Estilo.DORADO));
        }
        panel.agregar(Area.archivo(panel.libre(), panel.getHeight() - 14 - (suyos.isEmpty() ? 0 : 30), documento.texto(),
                texto -> documento.escribir("texto", texto)));
    }
}
