package rebalia.pruebas;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import rebalia.mod.RebaliaMod;
import rebalia.mod.datos.Hora;
import rebalia.mod.datos.Problema;
import rebalia.mod.entidad.NpcEntity;
import rebalia.mod.poblacion.Archivador;
import rebalia.mod.poblacion.Poblacion;

/**
 * Un patio con sus propios NPCs y jugadores para una prueba. Solo hay una población por servidor,
 * así que cada prueba va en su propio lote y al empezar quita lo que dejó la anterior.
 */
final class Escenario {
    /** La altura a la que se camina en «patio.nbt». */
    static final int SUELO = 2;
    private static final List<JugadorFalso> JUGADORES = new ArrayList<>();
    private static final Pattern LUGAR = Pattern.compile("@([\\d.]+),([\\d.]+)");

    final GameTestHelper prueba;
    final ServerLevel nivel;

    Escenario(GameTestHelper prueba, String hora) {
        this.prueba = prueba;
        this.nivel = prueba.getLevel();
        // El servidor de pruebas no trae ninguna distancia puesta y solo cargaría el chunk de cada jugador.
        nivel.getServer().getPlayerList().setViewDistance(8);
        nivel.getServer().getPlayerList().setSimulationDistance(8);
        JUGADORES.forEach(JugadorFalso::desconectar);
        JUGADORES.clear();
        vaciar(Archivador.carpeta());
        cargar();
        nivel.setDayTime(Hora.aTicks(hora));
        llover(false);
    }

    /** Empieza o deja de llover en ese momento, sin nublarse poco a poco. */
    void llover(boolean lluvia) {
        nivel.setWeatherParameters(lluvia ? 0 : 20_000, lluvia ? 20_000 : 0, lluvia, false);
        nivel.setRainLevel(lluvia ? 1 : 0);
    }

    /** Va de un lado del patio al otro a las 7:00. */
    static Escenario conCaminante(GameTestHelper prueba) {
        return conCaminante(prueba, "@20.5,11.5");
    }

    static Escenario conCaminante(GameTestHelper prueba, String este) {
        var escenario = new Escenario(prueba, "6:58");
        escenario.escribir("caminos/patio.yml", """
                puntos:
                  oeste: @2.5,11.5
                  este: %s
                caminos:
                  - [oeste, este]
                """.formatted(este));
        escenario.escribir("npcs/nora.yml", """
                nombre: Nora
                velocidad: 0.13
                agenda:
                  variacion: 0
                  horas:
                    - {hora: 7:00, hacer: esperar, en: este}
                    - {hora: 6:00, hacer: esperar, en: oeste}
                """);
        escenario.cargar();
        return escenario;
    }

    private static void vaciar(Path carpeta) {
        try (Stream<Path> todo = Files.exists(carpeta) ? Files.walk(carpeta) : Stream.empty()) {
            for (Path ruta : todo.filter(r -> r.toString().matches(".*\\.(yml|png)")).sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(ruta);
            }
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    Poblacion poblacion() {
        return RebaliaMod.poblacion();
    }

    /**
     * Escribe un archivo. Cada «@x,z» del texto se cambia por ese lugar del patio en el mundo. Un NPC que no diga su «tipo»
     * no tiene mente, para que lo que siente no se mezcle con lo que se prueba.
     */
    void escribir(String archivo, String texto) {
        if (archivo.startsWith("npcs/") && !texto.contains("tipo: ")) {
            texto += (texto.endsWith("\n") ? "" : "\n") + "tipo: proposito\n";
        }
        String listo = LUGAR.matcher(texto).replaceAll(cual -> {
            Vec3 lugar = en(Double.parseDouble(cual.group(1)), Double.parseDouble(cual.group(2)));
            return String.format(Locale.ROOT, "[%s, %s, %s]", lugar.x, lugar.y, lugar.z);
        });
        Path ruta = Archivador.carpeta().resolve(archivo);
        try {
            Files.createDirectories(ruta.getParent());
            Files.writeString(ruta, listo);
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    void escribirAlFinal(String archivo, String texto) {
        try {
            Files.writeString(Archivador.carpeta().resolve(archivo), texto, StandardOpenOption.APPEND);
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    /** Pone en uso los archivos. No debe haber ninguno mal escrito. */
    void cargar() {
        List<Problema> problemas = Archivador.cargar(poblacion());
        prueba.assertTrue(problemas.isEmpty(), "Archivos mal escritos: " + problemas);
    }

    Vec3 en(double x, double z) {
        return prueba.absoluteVec(new Vec3(x, SUELO, z));
    }

    BlockPos bloque(int x, int y, int z) {
        return prueba.absolutePos(new BlockPos(x, SUELO + y, z));
    }

    JugadorFalso jugador(double x, double z) {
        Vec3 lugar = en(x, z);
        return jugador(lugar);
    }

    JugadorFalso jugador(Vec3 lugar) {
        return conectar("Falso" + JUGADORES.size(), lugar);
    }

    /** Uno que ya se había desconectado, con lo que tenía. */
    JugadorFalso jugadorQueVuelve(String nombre, double x, double z) {
        return conectar(nombre, en(x, z));
    }

    private JugadorFalso conectar(String nombre, Vec3 lugar) {
        var jugador = JugadorFalso.conectar(nivel, nombre, lugar.x, lugar.y, lugar.z);
        JUGADORES.add(jugador);
        return jugador;
    }

    NpcEntity cuerpo(String id) {
        var vecino = poblacion().vecino(id);
        return vecino == null ? null : vecino.cuerpo();
    }

    /** Si ese NPC está a menos de medio bloque de ese lugar del patio. */
    boolean estaEn(String id, double x, double z) {
        NpcEntity cuerpo = cuerpo(id);
        Vec3 lugar = en(x, z);
        return cuerpo != null && Math.hypot(cuerpo.getX() - lugar.x, cuerpo.getZ() - lugar.z) < 0.5;
    }

    void comando(JugadorFalso jugador, String comando) {
        jugador.mensajes.clear();
        nivel.getServer().getCommands().performPrefixedCommand(
                jugador.createCommandSourceStack().withPermission(2), comando);
    }

    /** Hace algo cuando el reloj del mundo llegue a esa hora. */
    void a(String hora, Runnable accion) {
        prueba.runAfterDelay(Math.floorMod(Hora.aTicks(hora) - nivel.getDayTime(), (long) Hora.DIA), accion);
    }

    /** Falla si Nora está más arriba que el piso del patio. */
    void revisarAltura(double tope) {
        NpcEntity nora = cuerpo("nora");
        if (nora != null) {
            Vec3 lugar = nora.position().subtract(en(0, 0));
            prueba.assertTrue(lugar.y < tope, "Nora se subió a algo en " + lugar);
        }
    }

    // ---- Construir ----

    void poner(int x, int y, int z, BlockState bloque) {
        nivel.setBlock(bloque(x, y, z), bloque, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /** Una casita de 7×7 con cama, silla y puerta. La puerta queda en (5, 8) y da al patio. */
    void casa() {
        for (int x = 2; x <= 8; x++) {
            for (int z = 2; z <= 8; z++) {
                if (x == 2 || x == 8 || z == 2 || z == 8) {
                    for (int y = 0; y < 3; y++) {
                        poner(x, y, z, Blocks.OAK_PLANKS.defaultBlockState());
                    }
                }
            }
        }
        puerta(5, 8);
        var cama = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        poner(3, 0, 4, cama.setValue(BedBlock.PART, BedPart.FOOT));
        poner(3, 0, 3, cama.setValue(BedBlock.PART, BedPart.HEAD));
        poner(7, 0, 4, Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
    }

    void puerta(int x, int z) {
        var puerta = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
        poner(x, 0, z, puerta);
        poner(x, 1, z, puerta.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    boolean puertaAbierta(int x, int z) {
        return nivel.getBlockState(bloque(x, 0, z)).getValue(DoorBlock.OPEN);
    }
}
