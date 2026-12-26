package rebalia.mod.charla;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Parecidos;
import rebalia.mod.datos.Problema;
import rebalia.mod.dialogo.Escrito;
import rebalia.mod.dialogo.EtiquetasDeFtb;
import rebalia.mod.dialogo.Menciones;
import rebalia.mod.dialogo.Misiones.Estado;
import rebalia.mod.dialogo.RevisionDeDialogos;

/**
 * Le avisa a FTB Quests en qué va una misión. Es código cerrado, así que se le habla solo con el comando que ya trae:
 * «ftbquests change_progress». Al revés, FTB Quests nos avisa con «/rebalia mision» como premio. Sin FTB Quests todo
 * lo demás funciona igual.
 */
public final class PuenteDeMisiones {
    private static final Logger REGISTRO = LogUtils.getLogger();
    private static final String FTB = "ftbquests";
    /** Una misión con esta etiqueta se completa al empezar. Sirve para que en el libro aparezca lo que sigue. */
    private static final String AL_INICIAR = "_inicio";

    private PuenteDeMisiones() {
    }

    static void avisar(ServerPlayer jugador, String mision, Estado antes, Estado ahora) {
        if (!ModList.get().isLoaded(FTB)) {
            return;
        }
        if (antes == Estado.COMPLETADA || ahora == Estado.SIN_EMPEZAR) {
            cambiar(jugador, "reset", mision, true);
            cambiar(jugador, "reset", mision + AL_INICIAR, false);
        }
        if (ahora == Estado.ACTIVA) {
            cambiar(jugador, "complete", mision + AL_INICIAR, false);
        } else if (ahora == Estado.COMPLETADA) {
            cambiar(jugador, "complete", mision, true);
        }
    }

    private static void cambiar(ServerPlayer jugador, String que, String etiqueta, boolean debeExistir) {
        // Sin las comillas, Minecraft no acepta el «#».
        String comando = "ftbquests change_progress %s %s \"#%s\"".formatted(jugador.getStringUUID(), que, etiqueta);
        var quien = jugador.server.createCommandSourceStack().withPermission(Commands.LEVEL_GAMEMASTERS).withSuppressedOutput()
                .withCallback((bien, resultado) -> {
                    if (!bien && debeExistir) {
                        REGISTRO.warn("FTB Quests no pudo hacer «{}». ¿Alguna misión tiene la etiqueta «{}»?", comando, etiqueta);
                    }
                });
        jugador.server.getCommands().performPrefixedCommand(quien, comando);
    }

    /** Las misiones que nombran los diálogos y que no están en FTB Quests. Cada una se avisa una vez. */
    public static List<Problema> avisos(Datos datos) {
        List<Problema> avisos = new ArrayList<>();
        if (!ModList.get().isLoaded(FTB)) {
            return avisos;
        }
        Set<String> hay = etiquetas(FMLPaths.CONFIGDIR.get().resolve(FTB).resolve("quests"));
        Map<String, Problema> faltan = new HashMap<>();
        for (Escrito escrito : RevisionDeDialogos.escritos(datos)) {
            escrito.menciones().de(Menciones.Tipo.MISION).filter(una -> !hay.contains(una.nombre())).forEach(una ->
                    faltan.computeIfAbsent(una.nombre(), nombre -> {
                        var problema = new Problema(escrito.archivo(), una.linea(), "ninguna misión de FTB Quests tiene la etiqueta «"
                                + nombre + "»" + Parecidos.pista(nombre, hay) + ". Se pone al editar la misión, en «Tags». "
                                + "Si no debe salir en su libro, ignora este aviso", false);
                        avisos.add(problema);
                        return problema;
                    }));
        }
        return avisos;
    }

    private static Set<String> etiquetas(Path carpeta) {
        Set<String> todas = new TreeSet<>();
        if (!Files.isDirectory(carpeta)) {
            return todas;
        }
        try (Stream<Path> rutas = Files.walk(carpeta)) {
            for (Path ruta : rutas.filter(una -> una.toString().endsWith(".snbt")).toList()) {
                todas.addAll(EtiquetasDeFtb.en(Files.readString(ruta)));
            }
        } catch (IOException error) {
            REGISTRO.warn("No se pudieron leer las misiones de FTB Quests en {}", carpeta, error);
        }
        return todas;
    }
}
