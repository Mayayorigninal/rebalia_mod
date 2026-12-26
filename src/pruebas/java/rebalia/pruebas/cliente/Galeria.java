package rebalia.pruebas.cliente;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import rebalia.mod.apariencia.Andar;
import rebalia.mod.datos.Faena;
import rebalia.mod.entidad.Gesto;
import rebalia.mod.entidad.NpcEntity;
import rebalia.mod.entidad.Presencia;
import rebalia.mod.poblacion.Archivador;

/** Una fila de NPCs, cada uno con un gesto distinto y con su nombre, para ver todas las animaciones de una vez. */
final class Galeria {
    private static boolean abierta;

    private Galeria() {
    }

    /** Escribe a la gente alrededor de (0, -60, 0). Falta «/rebalia recargar». */
    static void escribir() throws IOException {
        Path carpeta = Archivador.carpeta();
        StringBuilder puntos = new StringBuilder("puntos:\n");
        for (Gesto gesto : Gesto.values()) {
            int i = gesto.ordinal();
            String id = "gesto_" + i;
            puntos.append("  %s: {en: [%s, -60, 0.5], mira: %d}%n".formatted(id, i * 1.6 - 7, i % 2 * 30 - 15));
            Files.createDirectories(carpeta.resolve("npcs/galeria"));
            Files.writeString(carpeta.resolve("npcs/galeria/" + id + ".yml"), """
                    nombre: %s
                    repertorio: nada
                    agenda: [{hora: 0:00, hacer: %s, en: %s}]
                    %s
                    """.formatted(gesto.nombre(), gesto == Gesto.NINGUNO ? "sentarse" : "esperar", id,
                    gesto == Gesto.TRABAJAR ? "mano: minecraft:iron_axe" : gesto == Gesto.COMER ? "mano: minecraft:bread" : ""));
        }
        Files.createDirectories(carpeta.resolve("caminos"));
        Files.writeString(carpeta.resolve("caminos/galeria.yml"), String.format(Locale.ROOT, puntos.toString()));
        abierta = true;
    }

    /** Una fila con cada forma de trabajar, y detrás seis personas que pasean, cada una con su forma de andar. */
    static void oficios() throws IOException {
        Path carpeta = Archivador.carpeta();
        Files.createDirectories(carpeta.resolve("caminos"));
        Files.createDirectories(carpeta.resolve("npcs/galeria"));
        StringBuilder puntos = new StringBuilder("puntos:\n");
        StringBuilder caminos = new StringBuilder("caminos:\n");
        for (Faena faena : Faena.values()) {
            int i = faena.ordinal();
            puntos.append(String.format(Locale.ROOT, "  f%d: {en: [%s, -60, 0.5], mira: %d}%n", i, i * 1.6 - 10.5, i % 2 == 0 ? 35 : -35));
            Files.writeString(carpeta.resolve("npcs/galeria/faena_" + i + ".yml"), """
                    nombre: %s
                    titulo: Oficio
                    repertorio: nada
                    faena: %s
                    agenda: [{hora: 0:00, hacer: trabajar, en: f%d}]
                    """.formatted(faena.nombre(), faena.nombre(), i));
        }
        for (Andar andar : Andar.values()) {
            int i = andar.ordinal();
            puntos.append("  a%d: [-12.5, -60, %d.5]%n  b%d: {en: [12.5, -60, %d.5], se_llama: el muelle}%n".formatted(i, -4 - i * 2, i, -4 - i * 2));
            caminos.append("  - [a%d, b%d]%n".formatted(i, i));
            Files.writeString(carpeta.resolve("npcs/galeria/andar_" + i + ".yml"), """
                    nombre: %s
                    repertorio: nada
                    apariencia: {andar: %s%s}
                    agenda: [{hora: 0:00, hacer: pasear, en: [a%d, b%d], pausa: 1}]
                    """.formatted(andar.nombre(), andar.nombre(), andar == Andar.SALTARIN ? ", estatura: 0.65, ropa: nino" : "", i, i));
        }
        Files.writeString(carpeta.resolve("caminos/galeria.yml"), puntos.toString() + caminos);
    }

    /** Tres vecinos en rueda: dos platican y otro espera. */
    static void platica() throws IOException {
        Path carpeta = Archivador.carpeta();
        Files.createDirectories(carpeta.resolve("caminos"));
        Files.createDirectories(carpeta.resolve("npcs/galeria"));
        Files.writeString(carpeta.resolve("caminos/galeria.yml"),
                "puntos:\n  a: {en: [-1, -60, 0.5], mira: 0}\n  b: {en: [1, -60, 0.5], mira: 0}\n  c: {en: [4, -60, 0.5], mira: 20}\n");
        String[] nombres = {"Marta Olmo", "Bruno Valle", "Lino Duna"};
        for (int i = 0; i < 3; i++) {
            Files.writeString(carpeta.resolve("npcs/galeria/platica_" + i + ".yml"), """
                    nombre: %s
                    agenda: [{hora: 0:00, hacer: esperar, en: %s}]
                    apariencia: {genero: %s}
                    %s
                    """.formatted(nombres[i], "abc".charAt(i), i == 0 ? "mujer" : "hombre", i == 0
                    ? "charlas: [[\"Te ves cansado, {vecino}.\", \"Dormí junto a la herrería.\", \"¿Y pudiste?\", \"No.\"]]"
                    : i == 2 ? "saludos: [\"¡Buenos días, {jugador}!\"]" : ""));
        }
    }

    /** Después de cada tick, antes de dibujar. */
    static void posar() {
        if (!abierta) {
            return;
        }
        try {
            for (Entity criatura : Minecraft.getInstance().level.entitiesForRendering()) {
                if (criatura instanceof NpcEntity npc) {
                    Gesto gesto = Gesto.valueOf(npc.getCustomName().getString().toUpperCase(Locale.ROOT));
                    for (String campo : new String[] {"gesto", "anterior"}) {
                        poner(npc, campo, gesto);
                    }
                    poner(npc, "desde", 0);
                    poner(npc, "desdeElAnterior", 0);
                }
            }
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(error);
        }
    }

    private static void poner(NpcEntity npc, String campo, Object valor) throws ReflectiveOperationException {
        Field field = Presencia.class.getDeclaredField(campo);
        field.setAccessible(true);
        field.set(npc.presencia(), valor);
    }
}
