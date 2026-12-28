package rebalia.mod.cliente.editor;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import rebalia.mod.datos.Indice;
import rebalia.mod.datos.Punto;

/** Lo que se puede escoger en cada tipo de campo. */
final class Listas {
    private Listas() {
    }

    static List<Escoger.Opcion> objetos() {
        return BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR).map(Listas::objeto).toList();
    }

    private static Escoger.Opcion objeto(Item item) {
        String id = BuiltInRegistries.ITEM.getKey(item).toString();
        return new Escoger.Opcion(id, item.getDescription().getString(), id.replace("minecraft:", ""), item.getDefaultInstance());
    }

    static List<Escoger.Opcion> sonidos() {
        return BuiltInRegistries.SOUND_EVENT.keySet().stream().map(id -> new Escoger.Opcion(id.toString()))
                .sorted(Comparator.comparing(Escoger.Opcion::valor)).toList();
    }

    /** Los puntos del mapa, primero los más cercanos al jugador. */
    static List<Escoger.Opcion> puntos() {
        var jugador = Minecraft.getInstance().player;
        String mundo = jugador.level().dimension().location().toString();
        return Mostrador.indice().puntos().stream()
                .sorted(Comparator.comparingDouble((Punto punto) -> punto.mundo().equals(mundo)
                        ? jugador.distanceToSqr(punto.x(), punto.y(), punto.z()) : Double.MAX_VALUE))
                .map(punto -> new Escoger.Opcion(punto.nombre(), punto.nombre(), punto.mundo().equals(mundo)
                        ? "a " + Math.round(Math.sqrt(jugador.distanceToSqr(punto.x(), punto.y(), punto.z()))) + " bloques"
                        : punto.mundo().replaceFirst(".*:", ""))).toList();
    }

    static List<Escoger.Opcion> npcs() {
        return Mostrador.indice().npcs().stream().map(npc -> new Escoger.Opcion(npc.id(), npc.nombre(), npc.id())).toList();
    }

    static List<Escoger.Opcion> compartidos(List<Indice.Suelto> cuales) {
        return cuales.stream().map(uno -> new Escoger.Opcion(uno.id(), uno.id(),
                uno.usos() == 1 ? "lo usa 1 NPC" : "lo usan " + uno.usos() + " NPCs")).toList();
    }

    /** Los que tienen un nombre para leerse, como los valores y las fes. */
    static List<Escoger.Opcion> conNombre(List<Indice.Suelto> cuales) {
        return cuales.stream().map(uno -> new Escoger.Opcion(uno.id(), uno.id(),
                uno.apodos().isEmpty() ? "" : uno.apodos().getFirst())).toList();
    }

    static List<Escoger.Opcion> con(List<Escoger.Opcion> primeras, List<Escoger.Opcion> despues) {
        return Stream.concat(primeras.stream(), despues.stream()).toList();
    }

    static List<Escoger.Opcion> simples(List<String> valores) {
        return valores.stream().map(Escoger.Opcion::new).toList();
    }
}
