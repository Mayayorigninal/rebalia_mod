package rebalia.mod.cliente.editor;

import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.datos.Problema;

/** Lo que el servidor encontró mal en el archivo, con su renglón. */
final class Avisos extends Emergente {
    private final Editor editor;

    Avisos(Editor editor) {
        super("Qué corregir", 320, 160);
        this.editor = editor;
    }

    @Override
    void llenar() {
        var panel = addRenderableWidget(new Panel(x + 1, y + 16, ancho - 2, alto - 38));
        for (Problema uno : editor.documento().problemas()) {
            boolean suyo = uno.archivo().equals(editor.documento().archivo());
            String donde = (suyo ? "" : uno.archivo() + (uno.linea() > 0 ? ", " : ""))
                    + (uno.linea() > 0 ? "línea " + uno.linea() : "");
            panel.agregar(Letrero.largo((donde.isEmpty() ? "" : donde + ": ") + uno.mensaje(), panel.libre(),
                    uno.grave() ? Estilo.ERROR : Estilo.DORADO));
        }
        panel.acomodar();
        var texto = Boton.justo("Ver el texto", () -> {
            onClose();
            editor.verTexto();
        });
        texto.setPosition(x + 6, y + alto - Estilo.ALTO - 5);
        addRenderableWidget(texto);
        var listo = Boton.justo("Entendido", this::onClose).color(Estilo.DORADO);
        listo.setPosition(x + ancho - 6 - listo.getWidth(), y + alto - Estilo.ALTO - 5);
        addRenderableWidget(listo);
    }
}
