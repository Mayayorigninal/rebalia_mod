package rebalia.mod.cliente;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Lo que cada jugador cambia en su computadora, en config/rebalia_mod/dibujo.toml. */
final class AjustesDelCliente {
    private static final ModConfigSpec.Builder HOJA = new ModConfigSpec.Builder();

    static final ModConfigSpec.IntValue MAXIMO = HOJA
            .comment("Cuántos NPCs se dibujan como máximo, empezando por los más cercanos. Baja este número si el juego va lento.")
            .defineInRange("npcs.maximo", 100, 5, 1000);
    static final ModConfigSpec.IntValue DISTANCIA = HOJA
            .comment("A cuántos bloques se dejan de dibujar.")
            .defineInRange("npcs.distancia", 64, 16, 256);

    static final ModConfigSpec ESPECIFICACION = HOJA.build();

    private AjustesDelCliente() {
    }
}
