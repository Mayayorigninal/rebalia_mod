package rebalia.mod.editor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import rebalia.mod.Ajustes;
import rebalia.mod.datos.Guardador;
import rebalia.mod.datos.Plantilla;

/** Saca muchos NPCs de uno, y los borra si quien los pidió se arrepiente. */
public final class MesaDePlantillas {
    /** Los archivos de los últimos que sacó cada quien. Solo se usa en el hilo del editor. */
    private static final Map<UUID, List<String>> ULTIMOS = new HashMap<>();

    private MesaDePlantillas() {
    }

    public static void sacar(ServerPlayer jugador, RedDelEditor.SacarVarios pedido) {
        if (pedido.cuantos() == 0) {
            deshacer(jugador);
            return;
        }
        int maximo = Ajustes.MAXIMO_DE_COPIAS_DE_UN_NPC.get();
        Plantilla.Ropa[] ropas = Plantilla.Ropa.values();
        if (pedido.cuantos() < 0 || pedido.cuantos() > maximo || pedido.ropa() < 0 || pedido.ropa() >= ropas.length) {
            Mesa.decir(jugador, "Se pueden sacar de 1 a " + maximo + " de una vez. Se cambia en «editor.sacar_varios» de ajustes.toml", true);
            return;
        }
        String quien = jugador.getGameProfile().getName();
        Mesa.hacer(jugador, (guardador, datos) -> {
            String texto = guardador.leer(pedido.archivo());
            if (texto == null) {
                Mesa.decir(jugador, "«" + pedido.archivo() + "» ya no existe", true);
                return;
            }
            Plantilla.Sacados sacados = new Plantilla(pedido.archivo(), texto, datos, new Random())
                    .sacar(new Plantilla.Pedido(pedido.cuantos(), ropas[pedido.ropa()], pedido.mezclados()));
            Guardador.Resultado resultado = guardador.guardarJuntos(sacados.archivos(), quien, datos);
            if (resultado.fin() != Guardador.Fin.GUARDADO) {
                Mesa.decir(jugador, resultado.problemas().getFirst().toString(), true);
                return;
            }
            ULTIMOS.put(jugador.getUUID(), List.copyOf(sacados.archivos().keySet()));
            Mesa.usar(jugador, datos, resultado.lectura(), () ->
                    Mesa.mandar(jugador, new RedDelEditor.Sacados(sacados.nombres(), sacados.sinCama())));
        });
    }

    private static void deshacer(ServerPlayer jugador) {
        Mesa.hacer(jugador, (guardador, datos) -> {
            List<String> suyos = ULTIMOS.remove(jugador.getUUID());
            if (suyos == null) {
                Mesa.decir(jugador, "Ya no hay nada que deshacer", true);
                return;
            }
            Map<String, String> borrar = new HashMap<>();
            suyos.forEach(archivo -> borrar.put(archivo, null));
            Guardador.Resultado resultado = guardador.guardarJuntos(borrar, jugador.getGameProfile().getName(), datos);
            if (resultado.fin() != Guardador.Fin.GUARDADO) {
                Mesa.decir(jugador, resultado.problemas().getFirst().toString(), true);
                return;
            }
            Mesa.usar(jugador, datos, resultado.lectura(), () -> Mesa.decir(jugador, "Se borraron los " + suyos.size() + " que salieron", false));
        });
    }
}
