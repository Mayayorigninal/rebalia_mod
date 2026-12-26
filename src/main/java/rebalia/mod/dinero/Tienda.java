package rebalia.mod.dinero;

import java.util.List;
import java.util.stream.Stream;
import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Escrito;
import rebalia.mod.dialogo.Menciones;

/**
 * Lo que dice un archivo de tiendas/. Varios NPCs pueden atender la misma, y entonces comparten lo que hay.
 *
 * @param nombre  lo que se lee arriba de la ventana, o null para que sea el del NPC
 * @param si      cuándo abre
 * @param cerrada lo que contesta el NPC cuando no
 * @param tope    lo más que le paga a un jugador por día, o null si lo dicen los ajustes
 */
public record Tienda(String id, String archivo, String nombre, Condicion si, String cerrada, List<Renglon> vende,
                     List<Renglon> compra, Long tope, Menciones menciones) implements Escrito {
    public Stream<Renglon> renglones() {
        return Stream.concat(vende.stream(), compra.stream());
    }

    /** Null si ya no está, porque alguien cambió el archivo. */
    public Renglon renglon(String clave) {
        return renglones().filter(uno -> uno.clave().equals(clave)).findFirst().orElse(null);
    }
}
