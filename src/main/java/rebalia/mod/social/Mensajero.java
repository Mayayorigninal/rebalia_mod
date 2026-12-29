package rebalia.mod.social;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import rebalia.mod.RebaliaMod;
import rebalia.mod.celular.Celular;

/** Los mensajes entre jugadores. A quien no está le esperan guardados. */
public final class Mensajero {
    /** En promedio uno cada tanto, aunque deja escribir varios seguidos. */
    private static final long PAUSA = 700;
    private static final int SEGUIDOS = 5;
    private static final int CONTACTOS = 500;
    /** Hasta cuándo está gastado lo que puede escribir cada quien. */
    private static final Map<UUID, Long> GASTADO = new HashMap<>();

    private Mensajero() {
    }

    static boolean noVaMuyRapido(ServerPlayer jugador) {
        long ahora = System.currentTimeMillis();
        long hasta = Math.max(GASTADO.getOrDefault(jugador.getUUID(), 0L), ahora) + PAUSA;
        if (hasta - ahora > PAUSA * SEGUIDOS) {
            return false;
        }
        GASTADO.put(jugador.getUUID(), hasta);
        return true;
    }

    private static Map<UUID, String> conocidos() {
        return RebaliaMod.mercado() == null ? Map.of() : RebaliaMod.mercado().buzon().conocidos();
    }

    /** Cómo se llama ese otro, o null si es él mismo o nunca ha entrado. */
    static String nombre(ServerPlayer jugador, UUID otro) {
        return otro.equals(jugador.getUUID()) ? null : conocidos().get(otro);
    }

    private static Conversaciones todas(MinecraftServer servidor) {
        return Almacen.de(servidor).conversaciones();
    }

    // ---- Lo que se ve ----

    public static void contactos(ServerPlayer jugador) {
        List<RedDeMensajes.Contacto> contactos = new ArrayList<>();
        conocidos().forEach((quien, nombre) -> {
            if (quien.equals(jugador.getUUID())) {
                return;
            }
            Conversaciones.Platica platica = todas(jugador.server).una(jugador.getUUID(), quien);
            Conversaciones.Mensaje ultimo = platica == null || platica.mensajes().isEmpty() ? null : platica.mensajes().getLast();
            contactos.add(new RedDeMensajes.Contacto(quien, nombre, jugador.server.getPlayerList().getPlayer(quien) != null,
                    ultimo == null ? "" : resumen(ultimo), ultimo == null ? -1 : Publicador.hace(ultimo.cuando()),
                    platica == null ? 0 : platica.sinLeer(jugador.getUUID())));
        });
        contactos.sort(Comparator.comparingLong((RedDeMensajes.Contacto uno) -> uno.hace() < 0 ? Long.MAX_VALUE : uno.hace())
                .thenComparing(uno -> !uno.conectado()).thenComparing(RedDeMensajes.Contacto::nombre, String.CASE_INSENSITIVE_ORDER));
        PacketDistributor.sendToPlayer(jugador, new RedDeMensajes.Contactos(contactos.stream().limit(CONTACTOS).toList()));
    }

    private static String resumen(Conversaciones.Mensaje mensaje) {
        return !mensaje.texto().isEmpty() ? mensaje.texto() : mensaje.adjunto().esVideo() ? "Video" : "Foto";
    }

    private static RedDeMensajes.Mensaje ver(UUID quien, Conversaciones.Mensaje mensaje) {
        return new RedDeMensajes.Mensaje(mensaje.de().equals(quien), mensaje.texto(), Publicador.hace(mensaje.cuando()), mensaje.adjunto());
    }

    public static void platica(ServerPlayer jugador, UUID con) {
        String nombre = nombre(jugador, con);
        if (nombre == null) {
            return;
        }
        Conversaciones.Platica platica = todas(jugador.server).una(jugador.getUUID(), con);
        if (todas(jugador.server).leer(jugador.getUUID(), con)) {
            Almacen.de(jugador.server).setDirty();
        }
        PacketDistributor.sendToPlayer(jugador, new RedDeMensajes.Platica(con, nombre,
                platica == null ? List.of() : platica.mensajes().stream().map(uno -> ver(jugador.getUUID(), uno)).toList()));
    }

    public static void alEntrar(ServerPlayer jugador) {
        int cuantos = todas(jugador.server).sinLeer(jugador.getUUID());
        if (cuantos > 0) {
            PacketDistributor.sendToPlayer(jugador, new RedDeMensajes.SinLeer(cuantos));
        }
    }

    // ---- Escribir ----

    public static void escribir(ServerPlayer jugador, UUID para, String texto) {
        String limpio = Publicador.limpio(texto);
        if (limpio.isEmpty() || !Celular.lleva(jugador) || nombre(jugador, para) == null || !noVaMuyRapido(jugador)) {
            return;
        }
        mandar(jugador, para, limpio, Adjunto.NINGUNO);
    }

    /** Ya comprobado. */
    static void mandar(ServerPlayer de, UUID para, String texto, Adjunto adjunto) {
        Almacen almacen = Almacen.de(de.server);
        long ahora = System.currentTimeMillis();
        Conversaciones.Mensaje sobra = almacen.conversaciones().escribir(de.getUUID(), para, texto, adjunto, ahora);
        if (sobra != null) {
            almacen.tirar(sobra.adjunto().album());
        }
        almacen.recortar();
        var nuevo = new Conversaciones.Mensaje(de.getUUID(), texto, ahora, adjunto);
        String nombre = nombre(de, para);
        if (!de.hasDisconnected()) {
            PacketDistributor.sendToPlayer(de, new RedDeMensajes.Llego(para, nombre == null ? "" : nombre, ver(de.getUUID(), nuevo)));
        }
        ServerPlayer quien = de.server.getPlayerList().getPlayer(para);
        // Sin su celular no se entera, pero ahí lo encuentra después.
        if (quien != null && Celular.lleva(quien)) {
            PacketDistributor.sendToPlayer(quien, new RedDeMensajes.Llego(de.getUUID(), de.getGameProfile().getName(), ver(para, nuevo)));
        }
    }

    public static void olvidarTodo() {
        GASTADO.clear();
    }
}
