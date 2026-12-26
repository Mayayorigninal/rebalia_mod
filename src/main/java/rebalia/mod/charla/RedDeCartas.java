package rebalia.mod.charla;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import rebalia.mod.RebaliaMod;

/** Lo que el servidor y el juego se mandan sobre las cartas. */
public final class RedDeCartas {
    /** Cambia cuando cambian los mensajes, para que nadie entre con otra versión del mod. */
    private static final String VERSION = "1";

    /**
     * Una carta como se ve en la lista.
     *
     * @param hace  cuántos días del juego lleva ahí
     * @param texto solo si ya la abrió
     */
    public record Vista(int numero, String de, Component asunto, int hace, Optional<Component> texto) {
        static final StreamCodec<RegistryFriendlyByteBuf, Vista> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Vista::numero, ByteBufCodecs.STRING_UTF8, Vista::de,
                ComponentSerialization.STREAM_CODEC, Vista::asunto, ByteBufCodecs.VAR_INT, Vista::hace,
                ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs::optional), Vista::texto, Vista::new);
    }

    /**
     * Del servidor al jugador.
     *
     * @param abre  si se abre la ventana. Si no, solo se actualiza la que esté abierta
     * @param nota  por qué no se pudo abrir la carta, o ""
     */
    public record Mostrar(List<Vista> cartas, boolean abre, String nota) implements CustomPacketPayload {
        static final Type<Mostrar> TIPO = tipo("cartas");
        static final StreamCodec<RegistryFriendlyByteBuf, Mostrar> CODEC = StreamCodec.composite(
                Vista.CODEC.apply(ByteBufCodecs.list()), Mostrar::cartas, ByteBufCodecs.BOOL, Mostrar::abre,
                ByteBufCodecs.STRING_UTF8, Mostrar::nota, Mostrar::new);

        @Override
        public Type<Mostrar> type() {
            return TIPO;
        }
    }

    /** Del jugador al servidor: abrir esa carta, o tirarla. */
    public record Tocar(int numero, boolean tirar) implements CustomPacketPayload {
        static final Type<Tocar> TIPO = tipo("tocar_carta");
        static final StreamCodec<RegistryFriendlyByteBuf, Tocar> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Tocar::numero, ByteBufCodecs.BOOL, Tocar::tirar, Tocar::new);

        @Override
        public Type<Tocar> type() {
            return TIPO;
        }
    }

    /** Quién dibuja la ventana. En el servidor nadie; en el juego lo pone ClienteRebalia. */
    public static Consumer<Mostrar> alMostrar = mensaje -> { };

    private RedDeCartas() {
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> tipo(String nombre) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, nombre));
    }

    public static void registrar(RegisterPayloadHandlersEvent evento) {
        evento.registrar(VERSION)
                .playToClient(Mostrar.TIPO, Mostrar.CODEC, (mensaje, contexto) -> alMostrar.accept(mensaje))
                .playToServer(Tocar.TIPO, Tocar.CODEC, (mensaje, contexto) ->
                        Cartero.tocar((ServerPlayer) contexto.player(), mensaje.numero(), mensaje.tirar()));
    }
}
