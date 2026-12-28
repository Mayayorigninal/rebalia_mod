package rebalia.mod.cliente.editor;

import java.util.List;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Campo;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.mente.Importa;
import rebalia.mod.mente.Parentesco;
import rebalia.mod.mente.Rasgo;
import rebalia.mod.mente.Tipo;

/** Qué tanta mente tiene, cómo es, qué valora y a quién quiere desde antes. */
final class Personalidad extends Pestana {
    private static final String CARACTER = "caracter";
    private static final String IMPORTA = "le_importa";
    private static final String LAZOS = "lazos";

    Personalidad(Editor editor) {
        super(editor);
    }

    @Override
    String nombre() {
        return "Mente";
    }

    @Override
    void llenar(Panel panel) {
        String tipo = hoja().texto("tipo");
        panel.campo("Tipo", Selector.entre("Qué tanta mente tiene", tipo.equals(Tipo.ALDEANO.nombre()) ? "" : tipo, List.of(
                new Escoger.Opcion("", "Aldeano", "siente, recuerda y decide"),
                new Escoger.Opcion(Tipo.ENFOCADO.nombre(), "Enfocado", "igual, pero no deja su puesto"),
                new Escoger.Opcion(Tipo.PROPOSITO.nombre(), "De propósito", "sin mente, siempre atiende")),
                elegido -> poner(elegido, "tipo")));
        if (tipo.equals(Tipo.PROPOSITO.nombre())) {
            panel.nota("No siente ni recuerda. Es lo mejor para quien da misiones o vende algo que nunca debe faltar.");
            return;
        }
        boolean platica = !hoja().texto("platicar").matches("no|false");
        panel.campo("¿Cómo estás?", new Boton(platica ? "Se le puede preguntar" : "No contesta eso", () -> poner(platica ? "no" : "", "platicar"))
                .ayuda("Agrega esa pregunta a su diálogo, o le da uno si no tiene"));
        panel.titulo("Carácter");
        panel.nota("De 0 a 100. Lo que no digas sale al azar, siempre igual para este NPC.");
        for (Rasgo rasgo : Rasgo.values()) {
            rasgo(panel, rasgo);
        }
        panel.titulo("Lo que más le importa");
        List<String> valora = hoja().textos(IMPORTA);
        for (int i = 0; i < valora.size(); i++) {
            Object[] ruta = hoja().nodo(IMPORTA).esLista() ? new Object[] {IMPORTA, i} : new Object[] {IMPORTA};
            panel.agregar(new Letrero(valora.get(i), 0, Estilo.TEXTO), Boton.justo("×", () -> cambiar(hoja -> hoja.quitar(ruta))));
        }
        panel.agregar(Selector.de("Qué le importa", "", "＋ Agregar", () -> Listas.simples(Importa.nombres()), false, elegido -> cambiar(hoja -> {
            if (!valora.contains(elegido)) {
                hoja.agregar(elegido, IMPORTA);
            }
        })));
        lazos(panel);
    }

    private void rasgo(Panel panel, Rasgo rasgo) {
        String escrito = hoja().texto(CARACTER, rasgo.nombre());
        double valor = switch (escrito) {
            case "bajo" -> 20;
            case "alto" -> 80;
            default -> escrito.matches("\\d{1,3}") ? Double.parseDouble(escrito) : 50;
        };
        panel.campo(rasgo.nombre(), new Deslizador(valor, 0, 100, 5, nuevo -> escribir(Integer.toString((int) nuevo), CARACTER, rasgo.nombre())),
                new Letrero(escrito.isEmpty() ? "al azar" : "", 44, Estilo.TENUE),
                Boton.justo("×", () -> cambiar(hoja -> hoja.quitar(CARACTER, rasgo.nombre()))).ayuda("Al azar").activo(!escrito.isEmpty()));
    }

    private void lazos(Panel panel) {
        panel.titulo("A quién conoce");
        panel.nota("Solo cuenta la primera vez. Después manda lo que pase entre ellos.");
        var nodo = hoja().nodo(LAZOS);
        if (nodo != null && nodo.esMapa()) {
            for (String id : List.copyOf(nodo.mapa().keySet())) {
                panel.campo(id, Selector.entre("Qué es de este NPC", hoja().texto(LAZOS, id, "es"), Listas.con(
                        List.of(new Escoger.Opcion("", "Conocido", "")), Listas.simples(Parentesco.palabras())), elegido -> poner(elegido, LAZOS, id, "es")),
                        new Campo(hoja().texto(LAZOS, id, "aprecio"), "aprecio", texto -> escribir(texto, LAZOS, id, "aprecio"))
                                .ayuda("De -100, odio, a 100, cariño"),
                        Boton.justo("×", () -> cambiar(hoja -> hoja.quitar(LAZOS, id))));
            }
        }
        panel.agregar(Selector.de("A quién conoce", "", "＋ Agregar", Listas::npcs, false,
                elegido -> cambiar(hoja -> hoja.poner("{aprecio: 40}", LAZOS, elegido))));
    }
}
