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

/**
 * Las fotos y los videos que se publican o se mandan. La galería de cada quien vive en su computadora: aquí solo viaja lo que
 * quiso compartir.
 *
 * <p>Para subir: {@link Empezar} y después los bytes en {@link Pedazo}, en orden y uno tras otro: primero la miniatura y luego
 * cada cuadro. Una foto es un video de un solo cuadro. Contesta un solo {@link Respuesta}.
 *
 * <p>Para ver: {@link Traer}, y llegan los {@link Trozo} en orden. Los bytes juntos los separa {@link Album#separar}.
 */
public final class RedDeFotos {
    private static final String VERSION = "1";
    /** Lo más que lleva cada {@link Pedazo} y cada {@link Trozo}. */
    public static final int PEDAZO = 30_000;
    /** Lo más que puede pesar una miniatura y un cuadro. */
    public static final int PESO_DE_LA_MINIATURA = 40_000;
    public static final int PESO_DE_UN_CUADRO = 300_000;
    /** Con más de un cuadro, lo más que puede pesar cada uno. */
    public static final int PESO_EN_VIDEO = 60_000;
    public static final int LARGO_DEL_TEXTO = 280;
    /** Para quién es si se publica en la red social. */
    public static final UUID PARA_TODOS = new UUID(0, 0);

    /**
     * @param envio  un número que escoge el celular y vuelve en {@link Respuesta}
     * @param para   {@link #PARA_TODOS} para publicarla, o el jugador a quien se le manda en un mensaje
     * @param pesos  los de la miniatura y de cada cuadro, en bytes. Vacío si solo es texto
     * @param porSegundo cuántos cuadros por segundo, o 0 si es una foto
     */
    public record Empezar(int envio, UUID para, String texto, List<Integer> pesos, int porSegundo) implements CustomPacketPayload {
        static final Type<Empezar> TIPO = tipo("empezar");
        public static final StreamCodec<RegistryFriendlyByteBuf, Empezar> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Empezar::envio,
                UUIDUtil.STREAM_CODEC, Empezar::para, ByteBufCodecs.stringUtf8(LARGO_DEL_TEXTO), Empezar::texto,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(1000)), Empezar::pesos, ByteBufCodecs.VAR_INT, Empezar::porSegundo, Empezar::new);

        @Override
        public Type<Empezar> type() {
            return TIPO;
        }
    }

    public record Pedazo(int envio, byte[] datos) implements CustomPacketPayload {
        static final Type<Pedazo> TIPO = tipo("pedazo");
        public static final StreamCodec<RegistryFriendlyByteBuf, Pedazo> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Pedazo::envio,
                ByteBufCodecs.byteArray(PEDAZO), Pedazo::datos, Pedazo::new);

        @Override
        public Type<Pedazo> type() {
            return TIPO;
        }
    }

    /** Cómo le fue a lo que se subió. {@code dicho} explica qué pasó, y va vacío si salió bien. */
    public record Respuesta(int envio, boolean bien, String dicho) implements CustomPacketPayload {
        static final Type<Respuesta> TIPO = tipo("respuesta");
        public static final StreamCodec<RegistryFriendlyByteBuf, Respuesta> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Respuesta::envio,
                ByteBufCodecs.BOOL, Respuesta::bien, ByteBufCodecs.STRING_UTF8, Respuesta::dicho, Respuesta::new);

        @Override
        public Type<Respuesta> type() {
            return TIPO;
        }
    }

    /** @param album el número que traen la publicación o el mensaje */
    public record Traer(int album, boolean miniatura) implements CustomPacketPayload {
        static final Type<Traer> TIPO = tipo("traer");
        public static final StreamCodec<RegistryFriendlyByteBuf, Traer> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Traer::album,
                ByteBufCodecs.BOOL, Traer::miniatura, Traer::new);

        @Override
        public Type<Traer> type() {
            return TIPO;
        }
    }

    /**
     * @param desde en qué byte empieza este trozo
     * @param total cuánto pesa todo; 0 si ya no existe
     */
    public record Trozo(int album, boolean miniatura, int desde, int total, byte[] datos) implements CustomPacketPayload {
        static final Type<Trozo> TIPO = tipo("trozo");
        public static final StreamCodec<RegistryFriendlyByteBuf, Trozo> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Trozo::album,
                ByteBufCodecs.BOOL, Trozo::miniatura, ByteBufCodecs.VAR_INT, Trozo::desde, ByteBufCodecs.VAR_INT, Trozo::total,
                ByteBufCodecs.byteArray(PEDAZO), Trozo::datos, Trozo::new);

        @Override
        public Type<Trozo> type() {
            return TIPO;
        }
    }

    /** Quién lo recibe en la computadora del jugador. En el servidor nadie; en el juego lo pone ClienteRebalia. */
    public static Consumer<CustomPacketPayload> alLlegar = mensaje -> { };

    private RedDeFotos() {
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> tipo(String nombre) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, "fotos/" + nombre));
    }

    public static void registrar(RegisterPayloadHandlersEvent evento) {
        evento.registrar(VERSION)
                .playToServer(Empezar.TIPO, Empezar.CODEC, (mensaje, contexto) -> Subidas.empezar((ServerPlayer) contexto.player(), mensaje))
                .playToServer(Pedazo.TIPO, Pedazo.CODEC, (mensaje, contexto) -> Subidas.pedazo((ServerPlayer) contexto.player(), mensaje))
                .playToServer(Traer.TIPO, Traer.CODEC, (mensaje, contexto) -> Subidas.traer((ServerPlayer) contexto.player(), mensaje))
                .playToClient(Respuesta.TIPO, Respuesta.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(Trozo.TIPO, Trozo.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje));
    }
}
