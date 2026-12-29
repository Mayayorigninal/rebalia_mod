package rebalia.mod.celular;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import rebalia.mod.RebaliaMod;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Guardador;
import rebalia.mod.datos.Problema;
import rebalia.mod.editor.Mesa;
import rebalia.mod.poblacion.Archivador;
import rebalia.mod.poblacion.Poblacion;

/** Guarda lo que se hace con el celular como lo haría el editor: en otro hilo, con copia, y solo si todo queda bien escrito. */
final class Escritorio {
    private static final Logger REGISTRO = LogUtils.getLogger();

    /** Qué dirá cada archivo que cambia. */
    interface Cambio {
        Map<String, String> hacer(Guardador guardador, Datos datos) throws IOException;
    }

    private Escritorio() {
    }

    /** @param despues se llama en el hilo del servidor con los avisos que quedaron, solo si se guardó */
    static void cambiar(ServerPlayer jugador, Cambio cambio, Consumer<List<Problema>> despues) {
        Poblacion poblacion = RebaliaMod.poblacion();
        Datos datos = poblacion.datos();
        String quien = jugador.getGameProfile().getName();
        Celular.gastarFoto(jugador);
        Mesa.enElEscritorio(guardador -> {
            try {
                Map<String, String> textos = cambio.hacer(guardador, datos);
                Guardador.Resultado resultado = guardador.guardarJuntos(textos, quien, datos);
                if (resultado.fin() != Guardador.Fin.GUARDADO) {
                    String motivo = resultado.problemas().stream().filter(Problema::grave).findFirst().map(Problema::toString).orElse("algo cambió mientras tanto");
                    fallo(jugador, "No se guardó: " + motivo);
                    return;
                }
                REGISTRO.info("{} cambió {} con el celular", quien, textos.keySet());
                jugador.server.execute(() -> {
                    if (RebaliaMod.poblacion() != poblacion) {
                        return;
                    }
                    if (poblacion.datos() == datos) {
                        Archivador.usar(poblacion, resultado.lectura());
                    } else {
                        // Alguien cambió algo mientras tanto, así que lo leído ya es viejo.
                        Archivador.cargar(poblacion);
                    }
                    despues.accept(resultado.problemas());
                    Celular.mirarOtraVez(jugador);
                });
            } catch (IllegalStateException | IllegalArgumentException noSePuede) {
                fallo(jugador, noSePuede.getMessage());
            } catch (IOException | RuntimeException error) {
                REGISTRO.error("El celular no pudo guardar lo que pidió {}", quien, error);
                fallo(jugador, "No se pudo: " + error.getMessage());
            }
        });
    }

    private static void fallo(ServerPlayer jugador, String motivo) {
        jugador.server.execute(() -> {
            Celular.decir(jugador, motivo, true);
            Celular.mirarOtraVez(jugador);
        });
    }
}
