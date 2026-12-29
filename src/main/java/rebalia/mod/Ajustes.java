package rebalia.mod;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.ConfigValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;
import net.neoforged.neoforge.common.ModConfigSpec.LongValue;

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

    public static final BooleanValue QUE_HACE = HOJA
            .comment("Si al apuntarle a un NPC se lee qué hace, como «Panadera, va a comer», bajo su nombre.")
            .define("npcs.decir_que_hace", true);

    public static final IntValue DISTANCIA_PARA_HABLAR = entero("dialogos.distancia", 8, 3, 64,
            "A cuántos bloques del NPC se corta la conversación.");
    public static final BooleanValue SIEMPRE_EN_VENTANA = HOJA
            .comment("Si todas las charlas se ven en la ventana, aunque el diálogo diga «mostrar: chat».")
            .define("dialogos.siempre_en_ventana", true);
    public static final IntValue ESPERA_DE_RESPUESTA = entero("dialogos.espera", 120, 10, 3600,
            "Cuántos segundos espera un NPC a que le contesten, o a que le compren algo, antes de despedirse y seguir con su día.");
    public static final ConfigValue<List<? extends String>> COMANDOS_BLOQUEADOS = HOJA
            .comment("Comandos que ningún diálogo puede usar, sin la diagonal. Los que piden permiso 3 o más, como op, ban "
                    + "o stop, nunca se pueden usar, estén aquí o no.")
            .defineListAllowEmpty("dialogos.comandos_bloqueados", List.of("gamemode", "defaultgamemode"), () -> "",
                    valor -> valor instanceof String);

    public static final ConfigValue<List<? extends Integer>> VALORES = HOJA
            .comment("Cuánto vale cada moneda, de la más chica a la más grande. La primera vale 1 y cada una debe ser un múltiplo de "
                    + "la anterior. Las cuentas no cambian al cambiar esto, pero lo que valen las monedas ya repartidas, sí.")
            .defineList("dinero.valores", List.of(1, 10, 100, 1000), () -> 1, valor -> valor instanceof Integer);
    public static final ConfigValue<String> NOMBRE_DE_UNA = HOJA
            .comment("Cómo se llama el dinero en los mensajes, cuando es una sola. El nombre de cada moneda está en su archivo de "
                    + "idioma, que se cambia con un paquete de recursos.")
            .define("dinero.nombre_de_una", "moneda");
    public static final ConfigValue<String> NOMBRE_DE_VARIAS = HOJA.define("dinero.nombre_de_varias", "monedas");
    public static final LongValue TOPE_POR_TIENDA = HOJA
            .comment("Lo más que una tienda le paga a cada jugador por día de verdad, en monedas de tier 1. Cada tienda puede decir "
                    + "otro con «tope». Con 0 no hay límite.")
            .defineInRange("dinero.tope_por_tienda", 300L, 0, 1_000_000_000);
    public static final LongValue TOPE_TOTAL = HOJA
            .comment("Lo más que le pagan entre todos los NPCs a cada jugador por día de verdad. Con 0 no hay límite.")
            .defineInRange("dinero.tope_total", 800L, 0, 1_000_000_000);
    public static final BooleanValue REGISTRAR_PAGOS = HOJA
            .comment("Si cada pago se anota en rebalia_mod/pagos/, dentro del mundo, en una hoja de cálculo por día.")
            .define("dinero.registrar_pagos", true);
    public static final IntValue DIAS_DE_REGISTRO = entero("dinero.dias_de_registro", 90, 1, 3650,
            "Cuántos días se guarda ese registro.");

    public static final IntValue DISTANCIA_DE_FRASES = entero("frases.distancia", 8, 3, 32,
            "A cuántos bloques de un jugador los NPCs dicen algo sin que les hablen.");
    public static final IntValue PAUSA_ENTRE_FRASES = entero("frases.pausa", 40, 0, 3600,
            "Segundos que un NPC tarda, más o menos, en volver a decir algo. Con 0 no dicen frases ni platican.");
    public static final IntValue SILENCIO = entero("frases.silencio", 5, 0, 600,
            "Segundos de silencio alrededor de un jugador después de cada frase, para que no hablen todos a la vez.");
    public static final IntValue MINUTOS_ENTRE_SALUDOS = entero("frases.saludar_cada", 10, 0, 1440,
            "Minutos que un NPC tarda en volver a saludar al mismo jugador. Con 0 no saludan.");

    public static final IntValue HISTORIAL = entero("frases.historial", 80, 0, 400,
            "Cuántas frases se guardan de lo que cada jugador habla con cada NPC, para volver a leerlas. Con 0 no se guarda nada nuevo.");

    public static final BooleanValue SE_NIEGAN = HOJA
            .comment("Si un NPC con mente puede negarse a atender a quien lo ofendió, aunque venda algo. Siempre acepta una disculpa.")
            .define("mente.se_niegan_a_atender", true);
    public static final BooleanValue DECIDEN_SOLOS = HOJA
            .comment("Si los aldeanos con mente dejan a veces su agenda para visitar a alguien, pedir perdón, reclamar o encerrarse. Nunca dejan de dormir.")
            .define("mente.deciden_solos", true);
    public static final BooleanValue CONSECUENCIAS_DEL_AMOR = HOJA
            .comment("Si enamorar a alguien trae consecuencias: celos de su pareja, familias que se oponen, alguien que también le quería. Nunca cuestan dinero ni cárcel.")
            .define("mente.consecuencias_del_amor", true);
    public static final IntValue MUEREN_DE_TRISTEZA = entero("mente.mueren_de_tristeza", 5, 0, 100,
            "De cada 100, qué tan probable es cada día que muera de tristeza quien lleva mucho en crisis sin consuelo. Solo si es «mortal». Con 0 nunca pasa.");
    public static final IntValue DIAS_DE_TRISTEZA = entero("mente.dias_de_tristeza", 10, 1, 1000,
            "Cuántos días del juego seguidos en crisis aguanta alguien antes de que eso pueda pasar. Que alguien lo consuele empieza la cuenta de nuevo.");
    public static final IntValue DIAS_ENTRE_TRISTEZAS = entero("mente.dias_entre_tristezas", 30, 0, 10000,
            "Cuántos días del juego pasan, como poco, entre una muerte de tristeza y la siguiente en todo el pueblo.");
    public static final BooleanValue CORAZONES = HOJA
            .comment("Si al apuntarle a un NPC con mente se ve un corazón que se llena con su aprecio.")
            .define("mente.mostrar_corazon", true);

    public static final BooleanValue MONSTRUOS_ATACAN = HOJA
            .comment("Si los monstruos atacan a los NPCs que pelean y a los que pueden morir.")
            .define("combate.monstruos_atacan_npcs", true);
    public static final ConfigValue<List<? extends String>> NUNCA_ATACAN = HOJA
            .comment("Lo que un NPC con «ataca: [monstruos]» no provoca. Sigue pudiendo atacarlo si su archivo lo nombra. Un creeper "
                    + "provocado explota en medio del pueblo.")
            .defineListAllowEmpty("combate.nunca_atacan", List.of("minecraft:creeper", "minecraft:warden", "minecraft:wither",
                    "minecraft:ender_dragon"), () -> "", valor -> valor instanceof String);
    public static final BooleanValue HUYEN = HOJA
            .comment("Si los NPCs que no pelean huyen del peligro. Con false solo miran.")
            .define("combate.huyen", true);
    public static final BooleanValue DEFIENDEN_DE_JUGADORES = HOJA
            .comment("Si los NPCs que pelean atacan a un jugador que golpea a otro NPC, o a ellos.")
            .define("combate.defienden_de_jugadores", true);
    public static final IntValue GOLPES_PERDONADOS = entero("combate.golpes_perdonados", 2, 0, 100,
            "Cuántos golpes puede dar un jugador en un minuto antes de que lo tomen por agresor. Si mata a alguien, no se le perdona.");
    public static final IntValue SEGUNDOS_PARA_CURARSE = entero("combate.segundos_para_curarse", 4, 1, 3600,
            "Cada cuántos segundos recupera un punto de vida un NPC herido. Medio corazón es un punto.");
    public static final IntValue DIAS_SIN_REEMPLAZO = entero("combate.dias_sin_reemplazo", 1, 0, 1000,
            "Cuántos amaneceres pasan antes de que alguien ocupe el lugar de un NPC muerto. Con 0 llega enseguida.");
    public static final BooleanValue AVISAR_MUERTES = HOJA
            .comment("Si los jugadores que están cerca leen en el chat que un NPC murió, y cómo.")
            .define("combate.avisar_muertes", true);

    public static final ConfigValue<List<? extends String>> EDITORES = HOJA
            .comment("Nombres de los jugadores que pueden crear y cambiar NPCs con «/rebalia editar» sin administrar el servidor. "
                    + "También se cambia con «/rebalia editores». Un diálogo puede dar objetos y ejecutar comandos: anota solo a "
                    + "gente de confianza.")
            .defineListAllowEmpty("editor.jugadores", List.of(), () -> "", valor -> valor instanceof String);
    public static final IntValue COPIAS_POR_ARCHIVO = entero("editor.copias", 30, 1, 1000,
            "Cuántas versiones anteriores de cada archivo se guardan en copias/, para poder deshacer un cambio.");

    public static final IntValue MAXIMO_DE_PRENDAS = entero("editor.prendas", 1000, 0, 20_000,
            "Cuántas prendas puede haber en prendas/ para que se siga pudiendo subir otra desde el editor.");
    public static final IntValue MAXIMO_DE_COPIAS_DE_UN_NPC = entero("editor.sacar_varios", 50, 1, 500,
            "Cuántos NPCs se pueden sacar de una vez de uno solo, con «Sacar varios».");

    static final ModConfigSpec ESPECIFICACION = HOJA.build();

    private Ajustes() {
    }

    private static IntValue entero(String nombre, int valor, int minimo, int maximo, String nota) {
        return HOJA.comment(nota).defineInRange(nombre, valor, minimo, maximo);
    }
}
