package rebalia.mod.editor;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Guardador;
import rebalia.mod.datos.Hoja;
import rebalia.mod.datos.HojaDeCaminos;
import rebalia.mod.datos.Indice;
import rebalia.mod.datos.Nombres;
import rebalia.mod.datos.Problema;
import rebalia.mod.entidad.Terreno;
import rebalia.mod.poblacion.Archivador;
import rebalia.mod.poblacion.Poblacion;

/**
 * Atiende al editor en el servidor. Leer y revisar los archivos se hace en otro hilo, de uno en uno, para que guardar un
 * NPC no trabe el juego. Lo que llega del jugador no se cree: aquí se vuelve a comprobar el permiso y el archivo.
 */
public final class Mesa {
    private static final Logger REGISTRO = LogUtils.getLogger();
    private static final int LARGO_DEL_NOMBRE = 60;
    private static final ExecutorService ESCRITORIO = Executors.newSingleThreadExecutor(tarea -> {
        var hilo = new Thread(tarea, "Editor de Rebalia");
        hilo.setDaemon(true);
        return hilo;
    });

    /** Algo que hacer con los archivos, fuera del hilo del servidor. */
    interface Tarea {
        void hacer(Guardador guardador, Datos datos) throws IOException;
    }

    private Mesa() {
    }

    static void hacer(ServerPlayer jugador, Tarea tarea) {
        Poblacion poblacion = RebaliaMod.poblacion();
        if (poblacion == null) {
            return;
        }
        if (!Editores.puede(jugador)) {
            decir(jugador, "No tienes permiso para editar NPCs. Pídeselo a quien administra el servidor", true);
            return;
        }
        Datos datos = poblacion.datos();
        var guardador = new Guardador(Archivador.carpeta(), Catalogo.incluido(), Ajustes.COPIAS_POR_ARCHIVO.get());
        ESCRITORIO.execute(() -> {
            try {
                tarea.hacer(guardador, datos);
            } catch (IllegalArgumentException | IllegalStateException noSePuede) {
                decir(jugador, noSePuede.getMessage(), true);
            } catch (IOException | RuntimeException error) {
                REGISTRO.error("El editor no pudo terminar lo que pidió {}", jugador.getGameProfile().getName(), error);
                decir(jugador, "No se pudo: " + error.getMessage(), true);
            }
        });
    }

    /** Para lo que cambia el propio servidor, sin un jugador que lo pida. */
    public static void enElEscritorio(Consumer<Guardador> tarea) {
        var guardador = new Guardador(Archivador.carpeta(), Catalogo.incluido(), Ajustes.COPIAS_POR_ARCHIVO.get());
        ESCRITORIO.execute(() -> tarea.accept(guardador));
    }

    static void decir(ServerPlayer jugador, String texto, boolean esError) {
        mandar(jugador, new RedDelEditor.Noticia(texto, esError));
    }

    /** Desde el hilo del servidor, para que todo le llegue en orden. */
    static void mandar(ServerPlayer jugador, CustomPacketPayload mensaje) {
        jugador.server.execute(() -> PacketDistributor.sendToPlayer(jugador, mensaje));
    }

    // ---- Abrir ----

    /** Abre la lista de NPCs, o ese archivo. */
    public static void abrir(ServerPlayer jugador, String archivo) {
        hacer(jugador, (guardador, datos) -> {
            mandarIndice(jugador, datos, archivo.isEmpty());
            if (!archivo.isEmpty()) {
                mandarArchivo(jugador, guardador, datos, archivo, "");
            }
        });
    }

    public static void pedir(ServerPlayer jugador, RedDelEditor.Pedir pedido) {
        if (pedido.copia().isEmpty()) {
            abrir(jugador, pedido.archivo());
        } else {
            hacer(jugador, (guardador, datos) -> mandarArchivo(jugador, guardador, datos, pedido.archivo(), pedido.copia()));
        }
    }

    private static void mandarIndice(ServerPlayer jugador, Datos datos, boolean abrir) throws IOException {
        mandar(jugador, new RedDelEditor.Catalogo(Indice.de(datos, Archivador.carpeta()), abrir));
    }

    private static void mandarArchivo(ServerPlayer jugador, Guardador guardador, Datos datos, String archivo, String copia)
            throws IOException {
        String actual = guardador.leer(archivo);
        String texto = copia.isEmpty() ? actual : guardador.copias().leer(archivo, copia);
        if (texto == null && copia.isEmpty() && datos.archivos().containsKey(archivo)) {
            // Un dibujo que alguien dejó en prendas/ y aún nadie describe.
            mandar(jugador, new RedDelEditor.Archivo(archivo, "", "tipo: ropa\n", false, List.of()));
            return;
        }
        if (texto == null) {
            decir(jugador, "«" + (copia.isEmpty() ? archivo : copia) + "» ya no existe", true);
            return;
        }
        if (texto.length() > Guardador.LARGO_MAXIMO) {
            decir(jugador, "«" + archivo + "» es demasiado largo para el editor. Cámbialo con un editor de texto", true);
            return;
        }
        mandar(jugador, new RedDelEditor.Archivo(archivo, Guardador.huella(actual), texto,
                !copia.isEmpty(), guardador.copias().de(archivo)));
    }

    // ---- Guardar ----

    public static void guardar(ServerPlayer jugador, RedDelEditor.Guardar pedido) {
        hacer(jugador, (guardador, datos) -> guardar(jugador, guardador, datos, pedido.archivo(), pedido.huella(),
                pedido.texto().orElse(null), problemas -> { }));
    }

    /** Guarda, pone en uso lo que cambió y le cuenta al jugador cómo le fue. */
    private static void guardar(ServerPlayer jugador, Guardador guardador, Datos datos, String archivo, String huella,
                                String texto, Consumer<List<Problema>> despues) throws IOException {
        String quien = jugador.getGameProfile().getName();
        Guardador.Resultado resultado = guardador.guardar(archivo, huella, texto, quien, datos);
        if (resultado.fin() != Guardador.Fin.GUARDADO) {
            responder(jugador, archivo, resultado.fin(), huella, resultado.problemas());
            return;
        }
        REGISTRO.info("{} {} {}", quien, texto == null ? "borró" : huella.isEmpty() ? "creó" : "cambió", archivo);
        enElServidor(jugador, poblacion -> {
            List<Problema> problemas = new ArrayList<>(resultado.problemas());
            // Si alguien más cambió la carpeta mientras se revisaba, lo leído ya es viejo.
            List<Problema> todos = poblacion.datos() == datos ? Archivador.usar(poblacion, resultado.lectura())
                    : Archivador.cargar(poblacion);
            todos.stream().filter(uno -> uno.archivo().equals(archivo) && !problemas.contains(uno)).forEach(problemas::add);
            responder(jugador, archivo, Guardador.Fin.GUARDADO, Guardador.huella(texto), problemas);
            despues.accept(problemas);
            Datos nuevos = poblacion.datos();
            hacer(jugador, (otro, nada) -> mandarIndice(jugador, nuevos, false));
        });
    }

    /** Pone en uso lo que se guardó sin pasar por la ventana de un archivo, y después hace eso. */
    static void usar(ServerPlayer jugador, Datos antes, Datos.Lectura lectura, Runnable despues) {
        enElServidor(jugador, poblacion -> {
            if (poblacion.datos() == antes) {
                Archivador.usar(poblacion, lectura);
            } else {
                Archivador.cargar(poblacion);
            }
            Datos nuevos = poblacion.datos();
            hacer(jugador, (otro, nada) -> {
                mandarIndice(jugador, nuevos, false);
                despues.run();
            });
        });
    }

    private static void responder(ServerPlayer jugador, String archivo, Guardador.Fin fin, String huella, List<Problema> problemas) {
        mandar(jugador, new RedDelEditor.Respuesta(archivo, fin.ordinal(), huella,
                problemas.subList(0, Math.min(problemas.size(), 50))));
    }

    static void enElServidor(ServerPlayer jugador, Consumer<Poblacion> tarea) {
        MinecraftServer servidor = jugador.server;
        servidor.execute(() -> {
            if (RebaliaMod.poblacion() != null) {
                tarea.accept(RebaliaMod.poblacion());
            }
        });
    }

    // ---- Crear ----

    public static void crear(ServerPlayer jugador, RedDelEditor.Crear pedido) {
        String nombre = pedido.nombre().strip();
        if (nombre.isEmpty() || nombre.length() > LARGO_DEL_NOMBRE) {
            decir(jugador, "El nombre lleva de 1 a " + LARGO_DEL_NOMBRE + " letras", true);
            return;
        }
        Aqui aqui = Aqui.de(jugador);
        hacer(jugador, (guardador, datos) -> {
            String id = Nombres.id(nombre, uno -> datos.fichas().containsKey(uno) || datos.caminos().punto("lugar_" + uno) != null);
            String archivo = "npcs/" + id + ".yml";
            if (guardador.leer(archivo) != null) {
                decir(jugador, "Ya existe " + archivo + ", pero está mal escrito. Corrígelo o bórralo primero", true);
                return;
            }
            Hoja hoja;
            if (pedido.como().isEmpty()) {
                String lugar = "lugar_" + id;
                if (!marcar(jugador, guardador, datos, lugar, aqui, (texto, esError) -> decir(jugador, texto, esError))) {
                    return;
                }
                hoja = new Hoja("");
                hoja.escribir(nombre, "nombre");
                hoja.poner("- {hora: 6:00, hacer: esperar, en: " + lugar + "}", "agenda");
            } else {
                hoja = new Hoja(guardador.leer(pedido.como()));
                hoja.quitar("id");
                hoja.escribir(nombre, "nombre");
            }
            enElServidor(jugador, poblacion -> hacer(jugador, (otro, ahora) ->
                    guardar(jugador, otro, ahora, archivo, "", hoja.texto(), problemas -> abrir(jugador, archivo))));
        });
    }

    /** Dónde está parado alguien. Se anota al pedir, porque puede seguir caminando. */
    private record Aqui(String mundo, double x, double y, double z, int mira, boolean techo) {
        static Aqui de(ServerPlayer jugador) {
            return new Aqui(jugador.level().dimension().location().toString(), redondear(jugador.getX()),
                    jugador.getBlockY() + (jugador.getY() - jugador.getBlockY() > 0.4 ? 0.5 : 0), redondear(jugador.getZ()),
                    Math.round(Mth.wrapDegrees(jugador.getYRot()) / 15) * 15,
                    Terreno.hayTecho(jugador.level(), jugador.getX(), jugador.getY(), jugador.getZ()));
        }

        private static double redondear(double valor) {
            return Math.floor(valor) + 0.5;
        }
    }

    public static void marcar(ServerPlayer jugador, String nombre) {
        marcar(jugador, nombre, (texto, esError) -> decir(jugador, texto, esError));
    }

    /** @param contar a quién se le dice cómo salió, y si salió mal */
    public static void marcar(ServerPlayer jugador, String nombre, BiConsumer<String, Boolean> contar) {
        Aqui aqui = Aqui.de(jugador);
        hacer(jugador, (guardador, datos) -> {
            if (!nombre.matches("[\\p{L}\\d_-]{1,60}")) {
                contar.accept("El nombre de un lugar solo puede llevar letras, números y _", true);
            } else if (datos.caminos().punto(nombre) != null) {
                contar.accept("Ya hay un lugar que se llama «" + nombre + "»", true);
            } else if (marcar(jugador, guardador, datos, nombre, aqui, contar)) {
                contar.accept("«" + nombre + "» queda donde estás parado", false);
            }
        });
    }

    /** Los lugares hechos con el editor van a un archivo por mundo. Para unirlos con caminos está «/rebalia camino». */
    private static boolean marcar(ServerPlayer jugador, Guardador guardador, Datos datos, String nombre, Aqui aqui,
                                  BiConsumer<String, Boolean> contar) throws IOException {
        String mundo = aqui.mundo.equals("minecraft:overworld") ? ""
                : "_" + aqui.mundo.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
        String archivo = "caminos/lugares" + mundo + ".yml";
        String actual = guardador.leer(archivo);
        var hoja = actual == null ? HojaDeCaminos.nueva(aqui.mundo) : new HojaDeCaminos(actual);
        hoja.ponerPunto(nombre, aqui.x, aqui.y, aqui.z);
        hoja.ponerDato(nombre, "mira", Integer.toString(aqui.mira));
        if (aqui.techo) {
            hoja.ponerDato(nombre, "techo", "sí");
        }
        Guardador.Resultado resultado = guardador.guardar(archivo, Guardador.huella(actual), hoja.texto(),
                jugador.getGameProfile().getName(), datos);
        if (resultado.fin() != Guardador.Fin.GUARDADO) {
            contar.accept(resultado.problemas().isEmpty() ? "Alguien más estaba marcando un lugar. Inténtalo otra vez"
                    : resultado.problemas().getFirst().toString(), true);
            return false;
        }
        usar(jugador, datos, resultado.lectura(), () -> { });
        return true;
    }
}
