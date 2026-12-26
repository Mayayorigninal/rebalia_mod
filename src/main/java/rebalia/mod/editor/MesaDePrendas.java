package rebalia.mod.editor;

import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import rebalia.mod.Ajustes;
import rebalia.mod.apariencia.Prenda;
import rebalia.mod.datos.Guardador;
import rebalia.mod.datos.Hoja;
import rebalia.mod.datos.Nombres;

/** Recibe la ropa, los peinados y las skins que suben los editores. */
public final class MesaDePrendas {
    /** Cuántas etiquetas puede llevar una prenda. */
    static final int ETIQUETAS = 12;
    private static final int LARGO = 60;

    private MesaDePrendas() {
    }

    public static void subir(ServerPlayer jugador, RedDelEditor.Subir pedido) {
        String nombre = pedido.nombre().strip();
        Prenda.Tipo[] tipos = Prenda.Tipo.values();
        if (nombre.isEmpty() || nombre.length() > LARGO || pedido.etiquetas().stream().anyMatch(una -> una.length() > LARGO)) {
            Mesa.decir(jugador, "El nombre y cada etiqueta llevan de 1 a " + LARGO + " letras", true);
            return;
        }
        if (pedido.tipo() < 0 || pedido.tipo() >= tipos.length || !Set.of("mujer", "hombre", Prenda.TODOS).contains(pedido.genero())) {
            return;
        }
        Prenda.Tipo tipo = tipos[pedido.tipo()];
        String quien = jugador.getGameProfile().getName();
        Mesa.hacer(jugador, (guardador, datos) -> {
            if (datos.prendas().todas().size() >= Ajustes.MAXIMO_DE_PRENDAS.get()) {
                Mesa.decir(jugador, "Ya hay " + datos.prendas().todas().size() + " prendas, que es el máximo. Se cambia en «editor.prendas» de ajustes.toml",
                        true);
                return;
            }
            String id = Nombres.id(nombre, uno -> datos.prendas().todas().containsKey(uno));
            var hoja = new Hoja("");
            hoja.escribir(nombre, "nombre");
            hoja.escribir(tipo.nombre(), "tipo");
            hoja.escribir(pedido.genero(), "genero");
            List<String> etiquetas = pedido.etiquetas().stream().map(String::strip).filter(una -> !una.isEmpty()).toList();
            if (!etiquetas.isEmpty()) {
                hoja.poner("[" + String.join(", ", etiquetas.stream().map(Hoja::citar).toList()) + "]", "etiquetas");
            }
            hoja.escribir(quien, "autor");
            Guardador.Resultado resultado;
            try {
                resultado = guardador.subir("prendas/" + id + ".yml", pedido.png(), hoja.texto(), quien, datos);
            } catch (IllegalArgumentException noSirve) {
                Mesa.decir(jugador, "No se subió: " + noSirve.getMessage(), true);
                return;
            }
            if (resultado.fin() != Guardador.Fin.GUARDADO) {
                Mesa.decir(jugador, resultado.problemas().isEmpty() ? "Ya hay un archivo prendas/" + id + ". Ponle otro nombre"
                        : resultado.problemas().getFirst().toString(), true);
                return;
            }
            Mesa.usar(jugador, datos, resultado.lectura(), () ->
                    Mesa.mandar(jugador, new RedDelEditor.Subida(Prenda.PROPIA + id, tipo.ordinal())));
        });
    }
}
