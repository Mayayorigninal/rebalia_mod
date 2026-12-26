package rebalia.mod;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;

/** Valores del servidor que se cambian en config/rebalia_mod/ajustes.toml, sin tocar el código. */
public final class Ajustes {
    private static final ModConfigSpec.Builder HOJA = new ModConfigSpec.Builder();

    public static final IntValue APARECE = entero("npcs.aparece", 64, 16, 256,
            "A cuántos bloques de un jugador aparece un NPC. Más lejos solo se calcula dónde estaría.");
    public static final IntValue DESAPARECE = entero("npcs.desaparece", 80, 16, 320,
            "A cuántos bloques desaparece. Debe ser mayor que «aparece», para que no parpadee en el borde.");
    public static final IntValue CERCA = entero("npcs.cerca", 32, 8, 128,
            "Hasta cuántos bloques de un jugador el NPC hace todo. Más lejos camina con menos cálculos.");
    public static final IntValue MAXIMO = entero("npcs.maximo", 150, 1, 1000,
            "Cuántos NPCs pueden estar en el mundo a la vez. Los más lejanos esperan su turno.");
    public static final IntValue MAXIMO_CERCA = entero("npcs.maximo_cerca", 80, 1, 1000,
            "Cuántos de ellos pueden estar en el nivel «cerca» a la vez.");
    public static final IntValue APARECEN_POR_TICK = entero("npcs.aparecen_por_tick", 10, 1, 200,
            "Cuántos NPCs aparecen como máximo en cada tick, para no trabar al llegar a un pueblo.");
    public static final IntValue RUTAS_POR_TICK = entero("npcs.rutas_por_tick", 2, 1, 50,
            "Cuántas rutas se buscan como máximo por tick cuando un camino está tapado.");

    static final ModConfigSpec ESPECIFICACION = HOJA.build();

    private Ajustes() {
    }

    private static IntValue entero(String nombre, int valor, int minimo, int maximo, String nota) {
        return HOJA.comment(nota).defineInRange(nombre, valor, minimo, maximo);
    }
}
