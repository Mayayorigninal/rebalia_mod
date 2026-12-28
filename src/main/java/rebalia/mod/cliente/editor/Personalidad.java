package rebalia.mod.cliente.editor;

import java.util.List;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Campo;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.mente.Fe;
import rebalia.mod.mente.Parentesco;
import rebalia.mod.mente.Rasgo;
import rebalia.mod.mente.Tipo;

/** Qué tanta mente tiene, cómo es, qué valora y a quién quiere desde antes. */
final class Personalidad extends Pestana {
    private static final String CARACTER = "caracter";
    private static final String VALORES = "valores";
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
            cuanto(panel, CARACTER, rasgo.nombre());
        }
        panel.titulo("Lo que le importa");
        panel.nota("Igual: 50 es que le da lo mismo, y menos, que le parece mal.");
        var escritos = hoja().nodo(VALORES);
        List<String> suyos = escritos != null && escritos.esMapa() ? List.copyOf(escritos.mapa().keySet()) : List.of();
        suyos.forEach(valor -> cuanto(panel, VALORES, valor));
        panel.agregar(Selector.de("Qué le importa", "", "＋ Agregar", () -> Listas.conNombre(Mostrador.indice().valores().stream()
                .filter(uno -> !suyos.contains(uno.id())).toList()), false, elegido -> cambiar(hoja -> hoja.poner("80", VALORES, elegido))));
        panel.titulo("En qué cree");
        panel.campo("Fe", Selector.de("En qué cree", hoja().texto("fe"), "La que le toque", () -> Listas.con(
                List.of(new Escoger.Opcion("", "La que le toque", "casi siempre, la del pueblo"), new Escoger.Opcion(Fe.NINGUNA, "Ninguna", "")),
                Listas.conNombre(Mostrador.indice().fes())), false, elegido -> poner(elegido, "fe")));
        panel.campo("Qué tanto", Selector.entre("Qué tanto cree", hoja().texto("devocion"), Listas.con(
                List.of(new Escoger.Opcion("", "Al azar", "")), Listas.simples(Fe.Devocion.nombres())), elegido -> poner(elegido, "devocion")));
        lazos(panel);
    }

    private void cuanto(Panel panel, String donde, String cual) {
        String escrito = hoja().texto(donde, cual);
        double valor = switch (escrito) {
            case "bajo" -> 20;
            case "alto" -> 80;
            default -> escrito.matches("\\d{1,3}") ? Double.parseDouble(escrito) : 50;
        };
        panel.campo(cual, new Deslizador(valor, 0, 100, 5, nuevo -> escribir(Integer.toString((int) nuevo), donde, cual)),
                new Letrero(escrito.isEmpty() ? "al azar" : "", 44, Estilo.TENUE),
                Boton.justo("×", () -> cambiar(hoja -> hoja.quitar(donde, cual))).ayuda("Al azar").activo(!escrito.isEmpty()));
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
