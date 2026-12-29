package rebalia.mod.social;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;
import rebalia.mod.Ajustes;
import rebalia.mod.celular.Celular;

/**
 * Las fotos y videos que suben y bajan. Lo que sube se limpia con {@link Fotograma} en otro hilo antes de guardarse, y lo que baja
 * va poco a poco, para que un video no le quite la conexión al juego.
 */
public final class Subidas {
    private static final Logger REGISTRO = LogUtils.getLogger();
    /** Cuántos trozos se le mandan a cada quien por tick: 1.2 MB por segundo. */
    private static final int POR_TICK = 2;
    private static final int EN_FILA = 100;
    private static final int CUADROS_POR_SEGUNDO = 20;
    private static final long PAUSA_ENTRE_MENSAJES = 2_000;

    /** Algo que alguien está subiendo. */
    private record Envio(RedDeFotos.Empezar pedido, ByteBuffer datos) {
    }

    /** Lo que alguien está bajando y lo que sigue. */
    private static final class Bajada {
        private final Deque<RedDeFotos.Traer> fila = new ArrayDeque<>();
        private RedDeFotos.Traer actual;
        /** Null mientras se lee del disco. */
        private byte[] datos;
        private int van;
    }

    private static final Map<UUID, Envio> SUBEN = new HashMap<>();
    private static final Map<UUID, Bajada> BAJAN = new HashMap<>();
    private static final Map<UUID, Long> ULTIMA = new HashMap<>();

    private Subidas() {
    }

    // ---- Subir ----

    public static void empezar(ServerPlayer jugador, RedDeFotos.Empezar pedido) {
        SUBEN.remove(jugador.getUUID());
        String motivo = noSePuede(jugador, pedido);
        if (motivo != null) {
            contestar(jugador, pedido.envio(), motivo);
            return;
        }
        ULTIMA.put(jugador.getUUID(), System.currentTimeMillis());
        int peso = pedido.pesos().stream().mapToInt(uno -> uno).sum();
        if (peso == 0) {
            guardar(jugador, pedido, Adjunto.NINGUNO);
        } else {
            SUBEN.put(jugador.getUUID(), new Envio(pedido, ByteBuffer.allocate(peso)));
        }
    }

    private static boolean esParaTodos(RedDeFotos.Empezar pedido) {
        return pedido.para().equals(RedDeFotos.PARA_TODOS);
    }

    private static String noSePuede(ServerPlayer jugador, RedDeFotos.Empezar pedido) {
        if (!Celular.lleva(jugador)) {
            return Celular.SIN_CELULAR;
        }
        if (esParaTodos(pedido) && !Ajustes.RED_SOCIAL.get()) {
            return "La red social está apagada en este servidor";
        }
        if (!esParaTodos(pedido) && Mensajero.nombre(jugador, pedido.para()) == null) {
            return "No se le puede escribir a esa persona";
        }
        long pausa = esParaTodos(pedido) ? Ajustes.PAUSA_ENTRE_PUBLICACIONES.get() * 1000L : PAUSA_ENTRE_MENSAJES;
        long falta = ULTIMA.getOrDefault(jugador.getUUID(), 0L) + pausa - System.currentTimeMillis();
        if (falta > 0) {
            return "Espera " + (falta / 1000 + 1) + " segundos para mandar otra";
        }
        List<Integer> pesos = pedido.pesos();
        if (pesos.isEmpty()) {
            return Publicador.limpio(pedido.texto()).isEmpty() ? "Escribe algo o escoge una foto" : null;
        }
        boolean video = pesos.size() > 2;
        int cuadros = pesos.size() - 1;
        int maximo = video ? RedDeFotos.PESO_EN_VIDEO : RedDeFotos.PESO_DE_UN_CUADRO;
        if (cuadros < 1 || pesos.getFirst() > RedDeFotos.PESO_DE_LA_MINIATURA || pesos.stream().anyMatch(uno -> uno <= 0)
                || pesos.stream().skip(1).anyMatch(uno -> uno > maximo)) {
            return "La imagen pesa de más";
        }
        if (video && (pedido.porSegundo() < 1 || pedido.porSegundo() > CUADROS_POR_SEGUNDO
                || cuadros > pedido.porSegundo() * Ajustes.SEGUNDOS_DE_VIDEO.get())) {
            return "El video puede durar " + Ajustes.SEGUNDOS_DE_VIDEO.get() + " segundos como máximo";
        }
        return null;
    }

    public static void pedazo(ServerPlayer jugador, RedDeFotos.Pedazo pedazo) {
        Envio envio = SUBEN.get(jugador.getUUID());
        if (envio == null || envio.pedido.envio() != pedazo.envio()) {
            return;
        }
        if (pedazo.datos().length > envio.datos.remaining()) {
            SUBEN.remove(jugador.getUUID());
            contestar(jugador, pedazo.envio(), "La imagen llegó dañada. Intenta otra vez");
            return;
        }
        envio.datos.put(pedazo.datos());
        if (envio.datos.hasRemaining()) {
            return;
        }
        SUBEN.remove(jugador.getUUID());
        Almacen almacen = Almacen.de(jugador.server);
        int album = almacen.nuevoAlbum();
        Path entera = almacen.archivo(album, false);
        Path chica = almacen.archivo(album, true);
        CompletableFuture.supplyAsync(() -> escribir(envio, album, entera, chica), Util.ioPool()).whenCompleteAsync((adjunto, error) -> {
            if (error == null) {
                guardar(jugador, envio.pedido, adjunto);
                return;
            }
            almacen.tirar(album);
            Throwable causa = error.getCause() == null ? error : error.getCause();
            boolean conocido = causa instanceof IllegalArgumentException;
            if (!conocido) {
                REGISTRO.error("No se pudo guardar la foto {}", entera, causa);
            }
            contestar(jugador, envio.pedido.envio(), conocido ? causa.getMessage() : "El servidor no pudo guardar la foto");
        }, jugador.server);
    }

    /** Fuera del hilo del servidor. */
    private static Adjunto escribir(Envio envio, int album, Path entera, Path chica) {
        List<Fotograma> imagenes = new ArrayList<>();
        envio.datos.flip();
        for (int peso : envio.pedido.pesos()) {
            byte[] jpeg = new byte[peso];
            envio.datos.get(jpeg);
            imagenes.add(Fotograma.leer(jpeg));
        }
        Fotograma miniatura = imagenes.removeFirst();
        Fotograma primera = imagenes.getFirst();
        if (imagenes.stream().anyMatch(una -> una.ancho() != primera.ancho() || una.alto() != primera.alto())) {
            throw new IllegalArgumentException("Los cuadros del video miden distinto");
        }
        byte[] todo = Album.juntar(imagenes.stream().map(Fotograma::jpeg).toList());
        try {
            Files.createDirectories(entera.getParent());
            Files.write(entera, todo);
            Files.write(chica, miniatura.jpeg());
        } catch (IOException error) {
            throw new java.io.UncheckedIOException(error);
        }
        return new Adjunto(album, imagenes.size(), imagenes.size() > 1 ? envio.pedido.porSegundo() : 0, primera.ancho(), primera.alto(), todo.length);
    }

    private static void guardar(ServerPlayer jugador, RedDeFotos.Empezar pedido, Adjunto adjunto) {
        String texto = Publicador.limpio(pedido.texto());
        if (esParaTodos(pedido)) {
            Publicador.publicar(jugador, texto, adjunto);
        } else {
            Mensajero.mandar(jugador, pedido.para(), texto, adjunto);
        }
        contestar(jugador, pedido.envio(), null);
    }

    private static void contestar(ServerPlayer jugador, int envio, String motivo) {
        if (!jugador.hasDisconnected()) {
            PacketDistributor.sendToPlayer(jugador, new RedDeFotos.Respuesta(envio, motivo == null, motivo == null ? "" : motivo));
        }
    }

    // ---- Bajar ----

    public static void traer(ServerPlayer jugador, RedDeFotos.Traer pedido) {
        Bajada bajada = BAJAN.computeIfAbsent(jugador.getUUID(), nueva -> new Bajada());
        if (pedido.equals(bajada.actual) || bajada.fila.contains(pedido) || bajada.fila.size() >= EN_FILA) {
            return;
        }
        // Las miniaturas pasan antes que un video que alguien dejó bajando.
        if (pedido.miniatura()) {
            bajada.fila.addFirst(pedido);
        } else {
            bajada.fila.addLast(pedido);
        }
    }

    public static void tick(MinecraftServer servidor) {
        BAJAN.entrySet().removeIf(una -> {
            ServerPlayer jugador = servidor.getPlayerList().getPlayer(una.getKey());
            return jugador == null || !seguir(jugador, una.getValue());
        });
    }

    /** @return false si ya no le falta nada */
    private static boolean seguir(ServerPlayer jugador, Bajada bajada) {
        for (int i = 0; i < POR_TICK; i++) {
            if (bajada.actual == null) {
                if (bajada.fila.isEmpty()) {
                    return false;
                }
                leer(jugador, bajada, bajada.fila.removeFirst());
            }
            if (bajada.datos == null) {
                return true;
            }
            int largo = Math.min(RedDeFotos.PEDAZO, bajada.datos.length - bajada.van);
            byte[] trozo = new byte[largo];
            System.arraycopy(bajada.datos, bajada.van, trozo, 0, largo);
            PacketDistributor.sendToPlayer(jugador, new RedDeFotos.Trozo(bajada.actual.album(), bajada.actual.miniatura(), bajada.van,
                    bajada.datos.length, trozo));
            bajada.van += largo;
            if (bajada.van >= bajada.datos.length) {
                bajada.actual = null;
                bajada.datos = null;
            }
        }
        return true;
    }

    private static void leer(ServerPlayer jugador, Bajada bajada, RedDeFotos.Traer pedido) {
        bajada.actual = pedido;
        bajada.datos = null;
        bajada.van = 0;
        Almacen almacen = Almacen.de(jugador.server);
        boolean puede = Ajustes.RED_SOCIAL.get() && almacen.muro().todas().stream().anyMatch(una -> una.adjunto().album() == pedido.album())
                || almacen.conversaciones().puedeVer(jugador.getUUID(), pedido.album());
        if (pedido.album() <= 0 || !puede) {
            bajada.datos = new byte[0];
            return;
        }
        Path archivo = almacen.archivo(pedido.album(), pedido.miniatura());
        CompletableFuture.supplyAsync(() -> {
            try {
                return Files.readAllBytes(archivo);
            } catch (IOException error) {
                REGISTRO.warn("Falta la foto {}", archivo);
                return new byte[0];
            }
        }, Util.ioPool()).thenAcceptAsync(datos -> {
            if (bajada.actual == pedido) {
                bajada.datos = datos;
            }
        }, jugador.server);
    }

    /** La pausa entre publicaciones se queda: si no, bastaría salir y entrar para saltársela. */
    public static void olvidar(ServerPlayer jugador) {
        SUBEN.remove(jugador.getUUID());
        BAJAN.remove(jugador.getUUID());
    }

    public static void olvidarTodo() {
        SUBEN.clear();
        BAJAN.clear();
        ULTIMA.clear();
    }
}
