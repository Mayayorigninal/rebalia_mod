package rebalia.mod.cliente.editor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.apariencia.Prenda;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Estilo;

/** Lo que ha subido la gente del servidor, como se ofrece en las pestañas de ropa y de pelo. */
final class Prendas {
    private Prendas() {
    }

    /** @param etiqueta solo las que la tengan, o "" */
    static List<Prenda> hay(List<Prenda.Tipo> tipos, boolean mujer, boolean todas, String etiqueta) {
        return Mostrador.indice().prendas().stream().filter(una -> tipos.contains(una.tipo()) && (todas || una.es(mujer))
                && (etiqueta.isEmpty() || una.etiquetas().contains(etiqueta))).toList();
    }

    /** El título, el botón para subir otra y la galería. */
    static void llenar(Panel panel, Galeria.Encuadre encuadre, List<Prenda> hay, String puesta, Function<Prenda, Apariencia> probar,
                       Consumer<Prenda> alEscoger) {
        panel.agregar(new Letrero("De Rebalia", 0, Estilo.DORADO), Boton.justo("＋ Subir", () -> new SubirPrenda().abrir())
                .color(Estilo.DORADO).ayuda("Una imagen de tu computadora o de un enlace. Queda para todos"));
        if (hay.isEmpty()) {
            panel.nota("Aquí sale lo que suban ustedes. Todavía no hay nada que le quede.");
            return;
        }
        Prenda elegida = hay.stream().filter(una -> una.parte().equals(puesta)).findFirst().orElse(null);
        panel.agregar(new Galeria<>(panel, encuadre, hay, elegida, probar, Prendas::descripcion, alEscoger));
    }

    static String descripcion(Prenda una) {
        return una.nombre() + (una.autor().isEmpty() ? "" : ", de " + una.autor())
                + (una.etiquetas().isEmpty() ? "" : " (" + String.join(", ", una.etiquetas()) + ")");
    }

    /** Cuántos NPCs la llevan puesta. */
    static int usos(Prenda una) {
        return (int) Mostrador.indice().npcs().stream().filter(npc -> npc.apariencia() != null && partes(npc.apariencia()).stream()
                .anyMatch(parte -> Prenda.esPropia(parte) && Prenda.id(parte).equals(una.id()))).count();
    }

    private static List<String> partes(Apariencia una) {
        List<String> partes = new ArrayList<>(una.pelo());
        partes.add(una.piel());
        partes.add(una.ropa());
        return partes;
    }
}
