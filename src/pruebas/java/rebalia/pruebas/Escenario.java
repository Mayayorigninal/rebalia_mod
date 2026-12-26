package rebalia.pruebas;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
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
    }

    private static void vaciar(Path carpeta) {
        try (Stream<Path> todo = Files.exists(carpeta) ? Files.walk(carpeta) : Stream.empty()) {
            for (Path ruta : todo.filter(r -> r.toString().endsWith(".yml")).sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(ruta);
            }
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    Poblacion poblacion() {
        return RebaliaMod.poblacion();
    }

    /** Escribe un archivo. Cada «@x,z» del texto se cambia por ese lugar del patio en el mundo. */
    void escribir(String archivo, String texto) {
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
        var jugador = JugadorFalso.conectar(nivel, "Falso" + JUGADORES.size(), lugar.x, lugar.y, lugar.z);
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
}
