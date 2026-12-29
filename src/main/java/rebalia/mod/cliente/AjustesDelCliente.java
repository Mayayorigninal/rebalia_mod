package rebalia.mod.cliente;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Lo que cada jugador cambia en su computadora, en config/rebalia_mod/dibujo.toml. */
public final class AjustesDelCliente {
    private static final ModConfigSpec.Builder HOJA = new ModConfigSpec.Builder();

    static final ModConfigSpec.IntValue MAXIMO = HOJA
            .comment("Cuántos NPCs se dibujan como máximo, empezando por los más cercanos. Baja este número si el juego va lento.")
            .defineInRange("npcs.maximo", 100, 5, 1000);
    static final ModConfigSpec.IntValue DISTANCIA = HOJA
            .comment("A cuántos bloques se dejan de dibujar.")
            .defineInRange("npcs.distancia", 64, 16, 256);

    static final ModConfigSpec.IntValue LETRAS_POR_SEGUNDO = HOJA
            .comment("Qué tan rápido se escribe lo que dice un NPC. Con 0 aparece todo de una vez.")
            .defineInRange("dialogos.letras_por_segundo", 60, 0, 1000);
    static final ModConfigSpec.BooleanValue INTERCAMBIAR_LADOS = HOJA
            .comment("Pone los datos del vecino a la izquierda y las acciones a la derecha. Por defecto: acciones a la izquierda y datos a la derecha.")
            .define("dialogos.intercambiar_lados", false);

    static final ModConfigSpec.IntValue CODOS = HOJA
            .comment("Hasta cuántos bloques se dibujan con codos y rodillas que se doblan. Con 0, nunca.")
            .defineInRange("npcs.codos", 12, 0, 64);
    static final ModConfigSpec.IntValue GLOBOS = HOJA
            .comment("Cuántos globos con lo que dicen se ven a la vez, los de los NPCs más cercanos. Con 0, ninguno.")
            .defineInRange("globos.maximo", 3, 0, 20);

    static final ModConfigSpec.IntValue VOLUMEN_DEL_TRABAJO = HOJA
            .comment("Qué tan fuerte se oye trabajar a los NPCs, de 0 a 100. Con 0 trabajan en silencio.")
            .defineInRange("trabajo.volumen", 60, 0, 100);

    public static final ModConfigSpec.BooleanValue CELULAR_EDICION = HOJA
            .comment("Muestra las aplicaciones de edición del pueblo en el celular (solo si tienes permiso).")
            .define("celular.modo_edicion", false);
    public static final ModConfigSpec.BooleanValue CELULAR_OSCURO = HOJA
            .comment("Usa tema oscuro en las pantallas del celular.")
            .define("celular.tema_oscuro", false);
    public static final ModConfigSpec.IntValue CELULAR_TONO_LLAMADA = HOJA
            .comment("Tono de llamada del celular (0 a 4).")
            .defineInRange("celular.tono_llamada", 0, 0, 4);
    public static final ModConfigSpec.IntValue CELULAR_TONO_MENSAJE = HOJA
            .comment("Tono de mensaje del celular (0 a 4).")
            .defineInRange("celular.tono_mensaje", 0, 0, 4);
    public static final ModConfigSpec.IntValue CELULAR_VOLUMEN = HOJA
            .comment("Volumen de los tonos del celular, de 0 a 100.")
            .defineInRange("celular.volumen", 70, 0, 100);
    public static final ModConfigSpec.BooleanValue CELULAR_VIDEO_ALTO = HOJA
            .comment("Usa calidad alta (240x480) en videollamadas reales. Por defecto usa 128x256 para ahorrar ancho de banda.")
            .define("celular.video_alta_calidad", false);
    public static final ModConfigSpec.BooleanValue CELULAR_OCULTAR_VECINOS = HOJA
            .comment("Oculta las publicaciones y comentarios de los vecinos en la red social del celular.")
            .define("celular.ocultar_vecinos", false);

    static final ModConfigSpec ESPECIFICACION = HOJA.build();

    private AjustesDelCliente() {
    }
}
