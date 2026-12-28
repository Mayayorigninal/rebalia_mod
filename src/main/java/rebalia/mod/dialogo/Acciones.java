package rebalia.mod.dialogo;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import rebalia.mod.datos.Campos;
import rebalia.mod.datos.Nodo;
import rebalia.mod.dialogo.acciones.Abrir;
import rebalia.mod.dialogo.acciones.Anotar;
import rebalia.mod.dialogo.acciones.Atacar;
import rebalia.mod.dialogo.acciones.CambiarMision;
import rebalia.mod.dialogo.acciones.Cobrar;
import rebalia.mod.dialogo.acciones.Comando;
import rebalia.mod.dialogo.acciones.Dar;
import rebalia.mod.dialogo.acciones.EnviarCarta;
import rebalia.mod.dialogo.acciones.Olvidar;
import rebalia.mod.dialogo.acciones.Pagar;
import rebalia.mod.dialogo.acciones.Quitar;
import rebalia.mod.dialogo.acciones.Regalar;
import rebalia.mod.dialogo.acciones.Responder;
import rebalia.mod.dialogo.acciones.Sentir;
import rebalia.mod.dialogo.acciones.Sonido;

/** Todas las acciones que se pueden escribir en «hacer». Para agregar una, escribe su archivo y anótala aquí. */
public final class Acciones {
    private static final Map<String, Function<Lectura, Accion>> TIPOS = new TreeMap<>(Map.ofEntries(
            Map.entry("abrir", Abrir::leer),
            Map.entry("anotar", Anotar::leer),
            Map.entry("atacar", Atacar::leer),
            Map.entry("cobrar", Cobrar::leer),
            Map.entry("comando", Comando::leer),
            Map.entry("completar_mision", CambiarMision::completar),
            Map.entry("dar", Dar::leer),
            Map.entry("enviar_carta", EnviarCarta::leer),
            Map.entry("iniciar_mision", CambiarMision::iniciar),
            Map.entry("olvidar", Olvidar::leer),
            Map.entry("pagar", Pagar::leer),
            Map.entry("quitar", Quitar::leer),
            Map.entry("regalar", Regalar::leer),
            Map.entry("reiniciar_mision", CambiarMision::reiniciar),
            Map.entry("responder", Responder::leer),
            Map.entry("sentir", Sentir::leer),
            Map.entry("sonido", Sonido::leer)));

    private Acciones() {
    }

    public static Set<String> nombres() {
        return TIPOS.keySet();
    }

    /** Una acción o una lista de ellas. */
    static List<Accion> leer(Campos padre, Nodo nodo, Menciones menciones) {
        if (nodo.esLista()) {
            return nodo.lista().stream().flatMap(una -> leer(padre, una, menciones).stream()).toList();
        }
        Accion accion = Condiciones.unaDe(TIPOS, padre.de(nodo), menciones, "acción");
        return accion == null ? List.of() : List.of(accion);
    }

    /** Lo primero que el jugador no puede entregar de esa lista, o null si le alcanza para todo. */
    static Pedido leFalta(List<Accion> acciones, Contexto contexto) {
        List<Pedido> pedidos = acciones.stream().map(Accion::pide).filter(Objects::nonNull).toList();
        long dinero = pedidos.stream().filter(Pedido::esDinero).mapToLong(Pedido::cantidad).sum();
        if (dinero > contexto.monedas()) {
            return new Pedido(Pedido.MONEDAS, (int) Math.min(dinero, Integer.MAX_VALUE));
        }
        List<Pedido> objetos = pedidos.stream().filter(uno -> !uno.esDinero()).toList();
        return objetos.isEmpty() ? null : contexto.leFalta(objetos);
    }

    /** Si hoy ya no se le puede pagar todo lo que dan. */
    static boolean pasanDelTope(List<Accion> acciones, Contexto contexto) {
        long paga = acciones.stream().mapToLong(Accion::pagaConTope).sum();
        return paga > 0 && paga > contexto.quedaPorPagarle();
    }

    /** Primero cobra y al final entrega, para que un error a medias nunca regale nada. */
    static void hacer(List<Accion> acciones, Contexto contexto) {
        for (Accion accion : acciones) {
            if (accion.pide() != null) {
                accion.hacer(contexto);
            }
        }
        for (Accion accion : acciones) {
            if (accion.pide() == null) {
                accion.hacer(contexto);
            }
        }
    }
}
