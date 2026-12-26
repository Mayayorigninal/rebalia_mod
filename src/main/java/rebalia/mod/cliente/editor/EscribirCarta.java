package rebalia.mod.cliente.editor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.UnaryOperator;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Campo;
import rebalia.mod.datos.Hoja;

/** Una carta: quién la firma, lo que dice y lo que trae. */
final class EscribirCarta extends Pestana {
    private static final String TEXTO = "texto";
    private final ListaDeFormas formas = new ListaDeFormas(this);

    EscribirCarta(Editor editor) {
        super(editor);
    }

    @Override
    String nombre() {
        return "Carta";
    }

    @Override
    void llenar(Panel panel) {
        panel.campo("De", new Campo(hoja().texto("de"), "Quien la manda", texto -> escribir(texto, "de"))
                .ayuda("Vacío, la firma el NPC que la manda"));
        panel.campo("Asunto", new Campo(hoja().texto("asunto"), "Se ve antes de abrirla", texto -> escribir(texto, "asunto")));
        panel.titulo("Lo que dice");
        List<String> parrafos = parrafos();
        for (int i = 0; i < parrafos.size(); i++) {
            int cual = i;
            panel.agregar(new Campo(parrafos.get(i), "Un renglón en blanco", texto -> editor.cambiar(TEXTO, hoja ->
                    escribir(hoja, lista -> con(lista, cual, texto)))),
                    Boton.justo("×", () -> cambiar(hoja -> escribir(hoja, lista -> {
                        lista.remove(cual);
                        return lista;
                    }))).ayuda("Quitar").activo(parrafos.size() > 1));
        }
        panel.agregar(new Boton("＋ Otro párrafo", () -> cambiar(hoja -> escribir(hoja, lista -> {
            lista.add("…");
            return lista;
        }))));
        panel.nota("Sirven {jugador}, {npc}, {monedas} y {cuenta:clave}, como en los diálogos.");
        panel.titulo("Al abrirla, una sola vez");
        formas.acciones(panel, "hacer");
        panel.nota("Se manda desde un diálogo, con la acción «Mandar carta», o con /rebalia carta.");
    }

    private List<String> parrafos() {
        return new ArrayList<>(Arrays.asList(hoja().texto(TEXTO).stripTrailing().split("\n", -1)));
    }

    private static List<String> con(List<String> lista, int cual, String texto) {
        lista.set(cual, texto);
        return lista;
    }

    private void escribir(Hoja hoja, UnaryOperator<List<String>> cambio) {
        hoja.escribir(String.join("\n", cambio.apply(parrafos())) + "\n", TEXTO);
    }
}
