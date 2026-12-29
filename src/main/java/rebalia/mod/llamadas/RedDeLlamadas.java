package rebalia.mod.llamadas;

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
 * Llamadas y videollamadas. El celular solo enseña el último {@link Estado}: quién está, qué suena y si ya terminó lo decide el
 * servidor. La voz no pasa por aquí, la lleva Simple Voice Chat.
 */
public final class RedDeLlamadas {
    private static final String VERSION = "1";
    /** Lo más que puede pesar un cuadro, sea cual sea el ajuste del servidor. */
    public static final int PESO_DEL_CUADRO = 160_000;

    /** Cómo va la llamada para quien la mira. El orden viaja por la red. */
    public enum Fase {
        /** Le están llamando: suena su tono de llamada. */
        ENTRA,
        /** Llamó y nadie contesta todavía. */
        SUENA,
        EN_LLAMADA,
        /** Se acabó. {@link Estado#dicho} explica por qué. */
        TERMINO
    }

    /** Qué enseña la cámara. El orden viaja por la red. */
    public enum Video {
        APAGADO,
        /** No viaja imagen: cada computadora dibuja al personaje del otro con su {@link Pose} y su filtro. */
        LIGERO,
        /** La imagen del mundo, en {@link Cuadro}. */
        REAL
    }

    // ---- Del jugador al servidor ----

    /** Le llama a alguien, o lo suma a la llamada en la que ya está. */
    public record Marcar(UUID a) implements CustomPacketPayload {
        static final Type<Marcar> TIPO = tipo("marcar");
        public static final StreamCodec<RegistryFriendlyByteBuf, Marcar> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Marcar::a, Marcar::new);

        @Override
        public Type<Marcar> type() {
            return TIPO;
        }
    }

    /** Contestar, o con false rechazarla o colgar. */
    public record Contestar(int llamada, boolean si) implements CustomPacketPayload {
        static final Type<Contestar> TIPO = tipo("contestar");
        public static final StreamCodec<RegistryFriendlyByteBuf, Contestar> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Contestar::llamada,
                ByteBufCodecs.BOOL, Contestar::si, Contestar::new);

        @Override
        public Type<Contestar> type() {
            return TIPO;
        }
    }

    /**
     * Micrófono, cámara y filtro.
     *
     * @param video  el lugar de su {@link Video}. Si no hay lugar para otro video real, vuelve en LIGERO
     * @param filtro el nombre del filtro que lleva puesto, o vacío
     */
    public record Poner(boolean microfono, int video, String filtro) implements CustomPacketPayload {
        static final Type<Poner> TIPO = tipo("poner");
        public static final StreamCodec<RegistryFriendlyByteBuf, Poner> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Poner::microfono,
                ByteBufCodecs.VAR_INT, Poner::video, ByteBufCodecs.stringUtf8(32), Poner::filtro, Poner::new);

        @Override
        public Type<Poner> type() {
            return TIPO;
        }
    }

    /** Un cuadro de su cámara, en JPEG. Solo si su video es REAL. */
    public record Cuadro(byte[] jpeg) implements CustomPacketPayload {
        static final Type<Cuadro> TIPO = tipo("cuadro");
        public static final StreamCodec<RegistryFriendlyByteBuf, Cuadro> CODEC =
                StreamCodec.composite(ByteBufCodecs.byteArray(PESO_DEL_CUADRO), Cuadro::jpeg, Cuadro::new);

        @Override
        public Type<Cuadro> type() {
            return TIPO;
        }
    }

    // ---- Del servidor al jugador ----

    /** @param entro false si todavía le está sonando */
    public record Persona(UUID quien, String nombre, boolean entro, boolean microfono, int video, String filtro) {
        static final StreamCodec<RegistryFriendlyByteBuf, Persona> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Persona::quien,
                ByteBufCodecs.STRING_UTF8, Persona::nombre, ByteBufCodecs.BOOL, Persona::entro, ByteBufCodecs.BOOL, Persona::microfono,
                ByteBufCodecs.VAR_INT, Persona::video, ByteBufCodecs.STRING_UTF8, Persona::filtro, Persona::new);
    }

    /** Lo que el servidor deja mandar de video, para que el celular no mande de más. */
    public record Limites(int peso, int porSegundo) {
        static final StreamCodec<RegistryFriendlyByteBuf, Limites> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Limites::peso,
                ByteBufCodecs.VAR_INT, Limites::porSegundo, Limites::new);
    }

    /**
     * @param fase     el lugar de su {@link Fase}
     * @param personas todos, y quien mira va primero
     * @param segundos cuánto lleva
     * @param dicho    qué acaba de pasar: «Ana no contestó», «Sin Simple Voice Chat no hay sonido». Casi siempre vacío
     */
    public record Estado(int llamada, int fase, List<Persona> personas, int segundos, Limites limites, String dicho) implements CustomPacketPayload {
        static final Type<Estado> TIPO = tipo("estado");
        public static final StreamCodec<RegistryFriendlyByteBuf, Estado> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Estado::llamada,
                ByteBufCodecs.VAR_INT, Estado::fase, Persona.CODEC.apply(ByteBufCodecs.list()), Estado::personas, ByteBufCodecs.VAR_INT, Estado::segundos,
                Limites.CODEC, Estado::limites, ByteBufCodecs.STRING_UTF8, Estado::dicho, Estado::new);

        @Override
        public Type<Estado> type() {
            return TIPO;
        }
    }

    /** Un cuadro de la cámara de otro. */
    public record CuadroDe(UUID quien, byte[] jpeg) implements CustomPacketPayload {
        static final Type<CuadroDe> TIPO = tipo("cuadro_de");
        public static final StreamCodec<RegistryFriendlyByteBuf, CuadroDe> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, CuadroDe::quien,
                ByteBufCodecs.byteArray(PESO_DEL_CUADRO), CuadroDe::jpeg, CuadroDe::new);

        @Override
        public Type<CuadroDe> type() {
            return TIPO;
        }
    }

    /**
     * Cómo está parado alguien con video ligero, diez veces por segundo. Hace falta porque puede estar lejos o en otro mundo.
     *
     * @param giro   cuánto voltea la cabeza respecto al cuerpo, en grados
     * @param golpe  por dónde va su brazo, de 0 a 1
     */
    public record Pose(UUID quien, float giro, float inclina, float golpe, boolean agachado, boolean saltando) implements CustomPacketPayload {
        static final Type<Pose> TIPO = tipo("pose");
        public static final StreamCodec<RegistryFriendlyByteBuf, Pose> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Pose::quien,
                ByteBufCodecs.FLOAT, Pose::giro, ByteBufCodecs.FLOAT, Pose::inclina, ByteBufCodecs.FLOAT, Pose::golpe,
                ByteBufCodecs.BOOL, Pose::agachado, ByteBufCodecs.BOOL, Pose::saltando, Pose::new);

        @Override
        public Type<Pose> type() {
            return TIPO;
        }
    }

    /** Quién lo recibe en la computadora del jugador. En el servidor nadie; en el juego lo pone ClienteRebalia. */
    public static Consumer<CustomPacketPayload> alLlegar = mensaje -> { };

    private RedDeLlamadas() {
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> tipo(String nombre) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, "llamadas/" + nombre));
    }

    public static void registrar(RegisterPayloadHandlersEvent evento) {
        evento.registrar(VERSION)
                .playToServer(Marcar.TIPO, Marcar.CODEC, (mensaje, contexto) -> Telefonista.marcar((ServerPlayer) contexto.player(), mensaje.a()))
                .playToServer(Contestar.TIPO, Contestar.CODEC, (mensaje, contexto) ->
                        Telefonista.contestar((ServerPlayer) contexto.player(), mensaje.llamada(), mensaje.si()))
                .playToServer(Poner.TIPO, Poner.CODEC, (mensaje, contexto) -> Telefonista.poner((ServerPlayer) contexto.player(), mensaje))
                .playToServer(Cuadro.TIPO, Cuadro.CODEC, (mensaje, contexto) -> Telefonista.cuadro((ServerPlayer) contexto.player(), mensaje.jpeg()))
                .playToClient(Estado.TIPO, Estado.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(CuadroDe.TIPO, CuadroDe.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(Pose.TIPO, Pose.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje));
    }
}
