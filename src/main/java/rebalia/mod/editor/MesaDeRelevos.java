package rebalia.mod.editor;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.util.Map;
import java.util.Random;
import org.slf4j.Logger;
import rebalia.mod.RebaliaMod;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Ficha;
import rebalia.mod.datos.Guardador;
import rebalia.mod.datos.Relevo;
import rebalia.mod.poblacion.Archivador;
import rebalia.mod.poblacion.Vecino;

/** Escribe en el archivo de un NPC muerto a quien ocupa su lugar. De quien era queda una copia, como al editarlo. */
public final class MesaDeRelevos {
    private static final Logger REGISTRO = LogUtils.getLogger();
    /** Como firma las copias. */
    private static final String QUIEN = "relevo";

    private MesaDeRelevos() {
    }

    /**
     * @param listo se llama en el hilo del servidor, haya salido o no. Si no salió, el lugar se queda con la misma
     *              persona: es mejor que un oficio vacío para siempre
     */
    public static void buscar(Vecino vecino, Runnable listo) {
        var poblacion = vecino.poblacion();
        Datos datos = poblacion.datos();
        Ficha ficha = vecino.ficha();
        String archivo = datos.archivoDelNpc(ficha.id());
        Mesa.enElEscritorio(guardador -> {
            Datos.Lectura lectura = escribir(guardador, datos, ficha, archivo);
            poblacion.servidor().execute(() -> {
                if (RebaliaMod.poblacion() != poblacion) {
                    return;
                }
                if (lectura != null && poblacion.datos() == datos) {
                    Archivador.usar(poblacion, lectura);
                } else if (lectura != null) {
                    // Alguien cambió algo mientras tanto, así que lo leído ya es viejo.
                    Archivador.cargar(poblacion);
                }
                listo.run();
                RebaliaMod.ambiente().olvidar(vecino);
                REGISTRO.info("{} ocupa el lugar de {} ({})", vecino.ficha().nombre(), ficha.nombre(), ficha.id());
            });
        });
    }

    private static Datos.Lectura escribir(Guardador guardador, Datos datos, Ficha ficha, String archivo) {
        try {
            String texto = guardador.leer(archivo);
            if (texto == null) {
                return null;
            }
            String nuevo = Relevo.escribir(texto, ficha, datos, Catalogo.incluido(), new Random());
            Guardador.Resultado resultado = guardador.guardarJuntos(Map.of(archivo, nuevo), QUIEN, datos);
            if (resultado.fin() != Guardador.Fin.GUARDADO) {
                REGISTRO.warn("No llegó nadie nuevo por {}, así que vuelve quien estaba: {}", ficha.id(), resultado.problemas());
            }
            return resultado.lectura();
        } catch (IOException | RuntimeException error) {
            REGISTRO.error("No llegó nadie nuevo por {}, así que vuelve quien estaba", ficha.id(), error);
            return null;
        }
    }
}
