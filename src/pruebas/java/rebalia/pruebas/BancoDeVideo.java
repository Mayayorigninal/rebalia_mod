package rebalia.pruebas;

import java.util.List;
import net.minecraft.server.MinecraftServer;
import rebalia.mod.Ajustes;
import rebalia.mod.Registros;
import rebalia.mod.llamadas.Fase;
import rebalia.mod.llamadas.RedDeLlamadas;
import rebalia.mod.llamadas.Telefonista;
import rebalia.mod.llamadas.Video;
import rebalia.mod.social.Mensajero;
import rebalia.mod.social.RedDeMensajes;

/** Una videollamada entre jugadores falsos, para comparar cuánto gasta el video real y cuánto el ligero. */
final class BancoDeVideo {
    private static final int TICKS_POR_SEGUNDO = 20;
    /** Lo que pesa una {@link RedDeLlamadas.Pose}: quién es, cuatro ángulos y dos sí o no, más su nombre. */
    private static final int PESO_DE_LA_POSE = 16 + 3 * 4 + 2 + 24;

    private final List<JugadorFalso> todos;
    private final byte[] cuadro;
    private final Video video;
    private final long empezo = System.nanoTime();
    private int ticks;

    /** @param kb lo que pesa cada cuadro. Con 0, video ligero */
    BancoDeVideo(List<JugadorFalso> todos, int kb) {
        this.todos = List.copyOf(todos);
        this.cuadro = kb == 0 ? null : queMida(kb * 1000);
        this.video = kb == 0 ? Video.LIGERO : Video.REAL;
        Telefonista.olvidarTodo();
        JugadorFalso anterior = todos.getFirst();
        todos.forEach(uno -> uno.getInventory().add(Registros.CELULAR.toStack()));
        for (JugadorFalso otro : todos.subList(1, todos.size())) {
            Telefonista.marcar(anterior, otro.getUUID());
            Telefonista.contestar(otro, otro.ultimo(RedDeLlamadas.Estado.class).llamada(), true);
            // Que marque otro: cada quien debe esperar un segundo entre una llamada y la siguiente.
            anterior = otro;
        }
        for (JugadorFalso uno : todos) {
            Telefonista.poner(uno, new RedDeLlamadas.Poner(true, video.ordinal(), ""));
            uno.leer();
            uno.bytesDeVideo = 0;
            uno.cuadros = 0;
            uno.poses = 0;
        }
    }

    /** Una imagen con tantos colores que pese casi eso. */
    private static byte[] queMida(int bytes) {
        int lado = 16;
        byte[] jpeg = PruebasDeLaRedSocial.jpeg(lado, lado);
        for (byte[] otra = jpeg; otra.length <= bytes; otra = PruebasDeLaRedSocial.jpeg(lado, lado)) {
            jpeg = otra;
            lado += 4;
        }
        return jpeg;
    }

    /** Los jugadores falsos contestan a quien les llame, con video real y viéndose como un cuadro de colores. */
    static void contestar(List<JugadorFalso> todos) {
        for (JugadorFalso uno : todos) {
            var llego = uno.ultimo(RedDeMensajes.Llego.class);
            if (llego != null && !llego.mensaje().mio()) {
                Mensajero.escribir(uno, llego.con(), "¡Hola! Te leo desde lejos.");
            }
            var estado = uno.ultimo(RedDeLlamadas.Estado.class);
            if (estado != null && estado.fase() == Fase.ENTRA.ordinal()) {
                Telefonista.contestar(uno, estado.llamada(), true);
                var video = uno == todos.getFirst() ? Video.REAL : Video.LIGERO;
                Telefonista.poner(uno, new RedDeLlamadas.Poner(true, video.ordinal(), ""));
            } else if (estado != null && estado.fase() == Fase.EN_LLAMADA.ordinal()) {
                Telefonista.cuadro(uno, PruebasDeLaRedSocial.jpeg(128, 256));
                if (uno.ultimoCuadro != null) {
                    guardar(uno.ultimoCuadro);
                }
            }
        }
    }

    /** Lo que le llega a quien contesta, para verlo después. */
    private static void guardar(byte[] jpeg) {
        try {
            var carpeta = java.nio.file.Files.createDirectories(java.nio.file.Path.of("screenshots"));
            java.nio.file.Files.write(carpeta.resolve("video_recibido.jpg"), jpeg);
        } catch (java.io.IOException error) {
            throw new java.io.UncheckedIOException(error);
        }
    }

    void tick() {
        if (video == Video.REAL && ticks % (TICKS_POR_SEGUNDO / Ajustes.CUADROS_POR_SEGUNDO.get()) == 0) {
            todos.forEach(uno -> Telefonista.cuadro(uno, cuadro));
        }
        ticks++;
    }

    String resumen() {
        Telefonista.olvidarTodo();
        double segundos = (System.nanoTime() - empezo) / 1e9;
        long bytes = todos.stream().mapToLong(uno -> uno.bytesDeVideo + (long) uno.poses * PESO_DE_LA_POSE).sum();
        int cuadros = todos.stream().mapToInt(uno -> uno.cuadros).sum();
        return "Video %s con %d personas, %.0f s: el servidor manda %.1f KB/s en total y cada quien recibe %.1f KB/s, %.1f cuadros/s de cada uno"
                .formatted(video, todos.size(), segundos, bytes / segundos / 1000, bytes / segundos / 1000 / todos.size(),
                        cuadros / segundos / todos.size() / (todos.size() - 1));
    }
}
