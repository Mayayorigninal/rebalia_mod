package rebalia.mod.social;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import rebalia.mod.RebaliaMod;

/** Los mensajes entre jugadores. Con foto o video se mandan por {@link RedDeFotos.Empezar}, con «para» puesto en quien lo recibe. */
public final class RedDeMensajes {
    private static final String VERSION = "1";
    public static final int LARGO = RedDeFotos.LARGO_DEL_TEXTO;

    /** Los contactos: todos los que han entrado al servidor. Contesta {@link Contactos}. */
    public record PedirContactos() implements CustomPacketPayload {
        static final Type<PedirContactos> TIPO = tipo("pedir_contactos");
        public static final StreamCodec<RegistryFriendlyByteBuf, PedirContactos> CODEC = StreamCodec.unit(new PedirContactos());

        @Override
        public Type<PedirContactos> type() {
            return TIPO;
        }
    }

    /** Abre la plática con alguien, y con eso quedan leídos sus mensajes. Contesta {@link Platica}. */
    public record PedirPlatica(UUID con) implements CustomPacketPayload {
        static final Type<PedirPlatica> TIPO = tipo("pedir_platica");
        public static final StreamCodec<RegistryFriendlyByteBuf, PedirPlatica> CODEC =
                StreamCodec.composite(UUIDUtil.STREAM_CODEC, PedirPlatica::con, PedirPlatica::new);

        @Override
        public Type<PedirPlatica> type() {
            return TIPO;
        }
    }

    /** Contesta {@link Llego} también a quien lo manda, para que lo vea en su plática. */
    public record Escribir(UUID para, String texto) implements CustomPacketPayload {
        static final Type<Escribir> TIPO = tipo("escribir");
        public static final StreamCodec<RegistryFriendlyByteBuf, Escribir> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Escribir::para,
                ByteBufCodecs.stringUtf8(LARGO), Escribir::texto, Escribir::new);

        @Override
        public Type<Escribir> type() {
            return TIPO;
        }
    }

    /**
     * @param ultimo  lo último que se dijeron, o vacío
     * @param hace    segundos desde eso, o -1 si nunca han hablado
     */
    public record Contacto(UUID quien, String nombre, boolean conectado, String ultimo, long hace, int sinLeer) {
        static final StreamCodec<RegistryFriendlyByteBuf, Contacto> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Contacto::quien,
                ByteBufCodecs.STRING_UTF8, Contacto::nombre, ByteBufCodecs.BOOL, Contacto::conectado, ByteBufCodecs.STRING_UTF8, Contacto::ultimo,
                ByteBufCodecs.VAR_LONG, Contacto::hace, ByteBufCodecs.VAR_INT, Contacto::sinLeer, Contacto::new);
    }

    /** Primero con quien habló hace menos, y después los conectados. Sirve igual para la aplicación de llamadas. */
    public record Contactos(List<Contacto> todos) implements CustomPacketPayload {
        static final Type<Contactos> TIPO = tipo("contactos");
        public static final StreamCodec<RegistryFriendlyByteBuf, Contactos> CODEC =
                StreamCodec.composite(Contacto.CODEC.apply(ByteBufCodecs.list()), Contactos::todos, Contactos::new);

        @Override
        public Type<Contactos> type() {
            return TIPO;
        }
    }

    /** @param mio si lo escribió quien mira */
    public record Mensaje(boolean mio, String texto, long hace, RedSocial.Adjunto adjunto) {
        static final StreamCodec<RegistryFriendlyByteBuf, Mensaje> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Mensaje::mio,
                ByteBufCodecs.STRING_UTF8, Mensaje::texto, ByteBufCodecs.VAR_LONG, Mensaje::hace, RedSocial.Adjunto.CODEC, Mensaje::adjunto, Mensaje::new);
    }

    /** Lo que se guarda de esa plática, de lo más viejo a lo más nuevo. */
    public record Platica(UUID con, String nombre, List<Mensaje> mensajes) implements CustomPacketPayload {
        static final Type<Platica> TIPO = tipo("platica");
        public static final StreamCodec<RegistryFriendlyByteBuf, Platica> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Platica::con,
                ByteBufCodecs.STRING_UTF8, Platica::nombre, Mensaje.CODEC.apply(ByteBufCodecs.list()), Platica::mensajes, Platica::new);

        @Override
        public Type<Platica> type() {
            return TIPO;
        }
    }

    /**
     * Uno nuevo. Si no es suyo, suena el tono de mensaje. Si esa plática está abierta, hay que pedirla otra vez para que quede leído.
     *
     * @param con el otro, sea quien lo manda o quien lo recibe
     */
    public record Llego(UUID con, String nombre, Mensaje mensaje) implements CustomPacketPayload {
        static final Type<Llego> TIPO = tipo("llego");
        public static final StreamCodec<RegistryFriendlyByteBuf, Llego> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Llego::con,
                ByteBufCodecs.STRING_UTF8, Llego::nombre, Mensaje.CODEC, Llego::mensaje, Llego::new);

        @Override
        public Type<Llego> type() {
            return TIPO;
        }
    }

    /** Cuántos mensajes tiene sin leer. Llega al entrar al servidor, si hay alguno. */
    public record SinLeer(int cuantos) implements CustomPacketPayload {
        static final Type<SinLeer> TIPO = tipo("sin_leer");
        public static final StreamCodec<RegistryFriendlyByteBuf, SinLeer> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, SinLeer::cuantos, SinLeer::new);

        @Override
        public Type<SinLeer> type() {
            return TIPO;
        }
    }

    /** Quién lo recibe en la computadora del jugador. En el servidor nadie; en el juego lo pone ClienteRebalia. */
    public static Consumer<CustomPacketPayload> alLlegar = mensaje -> { };

    private RedDeMensajes() {
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> tipo(String nombre) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, "mensajes/" + nombre));
    }

    public static void registrar(RegisterPayloadHandlersEvent evento) {
        evento.registrar(VERSION)
                .playToServer(PedirContactos.TIPO, PedirContactos.CODEC, (mensaje, contexto) -> Mensajero.contactos((ServerPlayer) contexto.player()))
                .playToServer(PedirPlatica.TIPO, PedirPlatica.CODEC, (mensaje, contexto) -> Mensajero.platica((ServerPlayer) contexto.player(), mensaje.con()))
                .playToServer(Escribir.TIPO, Escribir.CODEC, (mensaje, contexto) ->
                        Mensajero.escribir((ServerPlayer) contexto.player(), mensaje.para(), mensaje.texto()))
                .playToClient(Contactos.TIPO, Contactos.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(Platica.TIPO, Platica.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(Llego.TIPO, Llego.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(SinLeer.TIPO, SinLeer.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje));
    }
}
