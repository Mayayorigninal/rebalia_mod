package rebalia.mod.entidad;

import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import rebalia.mod.RebaliaMod;

/**
 * Los dibujos de prendas/ que no vienen en el mod. Cada computadora pide solo los de los NPCs que va a dibujar, una vez. El
 * nombre que piden lleva la huella del dibujo: si cambia, el NPC llega con otro nombre y se vuelve a pedir.
 */
public final class RedDePrendas {
    private static final String VERSION = "1";
    private static final int LARGO = 128;
    /** Un PNG de 64×64 sin comprimir pesa unos 16,500. */
    private static final int PESO = 40_000;

    /** @param parte como «propia/vestido_azul/3f2a9c1b» */
    public record Pedir(String parte) implements CustomPacketPayload {
        static final Type<Pedir> TIPO = tipo("prendas/pedir");
        static final StreamCodec<RegistryFriendlyByteBuf, Pedir> CODEC =
                StreamCodec.composite(ByteBufCodecs.stringUtf8(LARGO), Pedir::parte, Pedir::new);

        @Override
        public Type<Pedir> type() {
            return TIPO;
        }
    }

    /** @param png vacío si ya no existe */
    public record Llega(String parte, byte[] png) implements CustomPacketPayload {
        static final Type<Llega> TIPO = tipo("prendas/llega");
        static final StreamCodec<RegistryFriendlyByteBuf, Llega> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(LARGO), Llega::parte, ByteBufCodecs.byteArray(PESO), Llega::png, Llega::new);

        @Override
        public Type<Llega> type() {
            return TIPO;
        }
    }

    /** Quién las guarda en la computadora del jugador. En el servidor nadie; en el juego lo pone ClienteRebalia. */
    public static Consumer<Llega> alLlegar = mensaje -> { };

    private RedDePrendas() {
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> tipo(String nombre) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, nombre));
    }

    public static void registrar(RegisterPayloadHandlersEvent evento) {
        evento.registrar(VERSION)
                .playToServer(Pedir.TIPO, Pedir.CODEC, (mensaje, contexto) -> mandar((ServerPlayer) contexto.player(), mensaje.parte()))
                .playToClient(Llega.TIPO, Llega.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje));
    }

    public static void mandar(ServerPlayer jugador, String parte) {
        if (RebaliaMod.poblacion() != null) {
            byte[] png = RebaliaMod.poblacion().datos().prendas().dibujos().getOrDefault(parte, new byte[0]);
            PacketDistributor.sendToPlayer(jugador, new Llega(parte, png));
        }
    }
}
