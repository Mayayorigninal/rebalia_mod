package rebalia.mod.charla;

import java.util.List;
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
import rebalia.mod.editor.MesaDeFrases;

/** Corregir desde el juego lo que un NPC acaba de decir. Solo se le manda a quien puede editar. */
public final class RedDeFrases {
    private static final String VERSION = "1";
    /** En {@link Corregir#que}. */
    public static final int CAMBIAR = 0;
    /** Se seguirá diciendo solo cuando no haya otra, hasta que alguien la rehaga. */
    public static final int NO_ME_GUSTA = 1;
    /** Vuelve a decir lo de antes y le quita la marca. */
    public static final int VOLVER = 2;

    /**
     * Un trozo de lo que se dijo. Una frase puede llevar varios, en orden, y cada uno se corrige aparte.
     *
     * @param numero   lo que se manda al corregirlo
     * @param frase    su lugar entre las de {@link Red.Mostrar#frases}
     * @param quien    el nombre de quien lo dijo
     * @param donde    su código y de qué archivo salió, para enseñarlo en pequeño
     * @param original como está escrito, con huecos como {jugador}
     * @param ahora    lo mismo, con lo que alguien ya haya corregido; es lo que se pone en el campo para cambiarlo
     * @param marcado  si ya se dijo que no gusta
     * @param dicho    lo que se leyó
     */
    public record Trozo(int numero, int frase, String quien, String donde, String original, String ahora, boolean marcado, Component dicho) {
        static final StreamCodec<RegistryFriendlyByteBuf, Trozo> CODEC = StreamCodec.of((bufer, uno) -> {
            bufer.writeVarInt(uno.numero);
            bufer.writeVarInt(uno.frase);
            bufer.writeUtf(uno.quien);
            bufer.writeUtf(uno.donde);
            bufer.writeUtf(uno.original);
            bufer.writeUtf(uno.ahora);
            bufer.writeBoolean(uno.marcado);
            ComponentSerialization.STREAM_CODEC.encode(bufer, uno.dicho);
        }, bufer -> new Trozo(bufer.readVarInt(), bufer.readVarInt(), bufer.readUtf(), bufer.readUtf(), bufer.readUtf(), bufer.readUtf(),
                bufer.readBoolean(), ComponentSerialization.STREAM_CODEC.decode(bufer)));

        static Trozo de(Oidas.Oida una) {
            var trozo = una.trozo();
            var origen = trozo.origen();
            String donde = origen.codigo().isEmpty() ? origen.archivo() : origen.codigo() + " · " + origen.archivo();
            return new Trozo(una.numero(), una.lugar(), una.quien(), donde, trozo.original(), trozo.texto(), trozo.marcado(), Formato.leer(trozo.dicho()));
        }
    }

    /**
     * Del servidor al jugador: de qué está hecho lo que se acaba de decir.
     *
     * @param turno el de {@link Red.Mostrar}, que llegó justo antes; o {@link Oidas#AL_AIRE} si son las últimas que oyó, de la
     *              más nueva a la más vieja, porque mandó {@link Pedir}
     */
    public record Corregibles(int turno, List<Trozo> trozos) implements CustomPacketPayload {
        static final Type<Corregibles> TIPO = tipo("frases_corregibles");
        static final StreamCodec<RegistryFriendlyByteBuf, Corregibles> CODEC = StreamCodec.composite(
                ByteBufCodecs.INT, Corregibles::turno, Trozo.CODEC.apply(ByteBufCodecs.list()), Corregibles::trozos, Corregibles::new);

        @Override
        public Type<Corregibles> type() {
            return TIPO;
        }
    }

    /** Del jugador al servidor: enséñame las últimas que oí, también las de los globos. */
    public record Pedir() implements CustomPacketPayload {
        static final Type<Pedir> TIPO = tipo("pedir_frases");
        static final StreamCodec<RegistryFriendlyByteBuf, Pedir> CODEC = StreamCodec.unit(new Pedir());

        @Override
        public Type<Pedir> type() {
            return TIPO;
        }
    }

    /** Del jugador al servidor. @param texto solo con {@link #CAMBIAR} */
    public record Corregir(int numero, int que, String texto) implements CustomPacketPayload {
        static final Type<Corregir> TIPO = tipo("corregir_frase");
        static final StreamCodec<RegistryFriendlyByteBuf, Corregir> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Corregir::numero, ByteBufCodecs.VAR_INT, Corregir::que, ByteBufCodecs.stringUtf8(1000), Corregir::texto,
                Corregir::new);

        @Override
        public Type<Corregir> type() {
            return TIPO;
        }
    }

    /**
     * Del servidor al jugador: cómo le fue.
     *
     * @param error   "" si se guardó; si no, qué hay que cambiar, y lo demás viene como estaba
     * @param trozo   como quedó
     * @param turno   en qué turno se dijo, {@link Oidas#AL_AIRE} o {@link Oidas#HISTORIAL}. En este, «frase» es su lugar en el historial y «entera» no sirve
     * @param entera  lo que ahora diría la frase completa, para ponerla en su lugar en la ventana
     */
    public record Corregida(String error, Trozo trozo, int turno, Component entera) implements CustomPacketPayload {
        static final Type<Corregida> TIPO = tipo("frase_corregida");
        static final StreamCodec<RegistryFriendlyByteBuf, Corregida> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Corregida::error, Trozo.CODEC, Corregida::trozo, ByteBufCodecs.INT, Corregida::turno,
                ComponentSerialization.STREAM_CODEC, Corregida::entera, Corregida::new);

        public static Corregida de(ServerPlayer jugador, String error, Oidas.Oida una) {
            return new Corregida(error, Trozo.de(una), una.turno(), Formato.leer(una.entera(), jugador.registryAccess()));
        }

        @Override
        public Type<Corregida> type() {
            return TIPO;
        }
    }

    /** Quién lo dibuja. En el servidor nadie; en el juego lo pone ClienteRebalia. */
    public static Consumer<Corregibles> alPoderCorregir = mensaje -> { };
    public static Consumer<Corregida> alCorregir = mensaje -> { };

    private RedDeFrases() {
    }

    public static Corregibles corregibles(int turno, List<Oidas.Oida> unas) {
        return new Corregibles(turno, unas.stream().map(Trozo::de).toList());
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> tipo(String nombre) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, nombre));
    }

    public static void registrar(RegisterPayloadHandlersEvent evento) {
        evento.registrar(VERSION)
                .playToClient(Corregibles.TIPO, Corregibles.CODEC, (mensaje, contexto) -> alPoderCorregir.accept(mensaje))
                .playToClient(Corregida.TIPO, Corregida.CODEC, (mensaje, contexto) -> alCorregir.accept(mensaje))
                .playToServer(Pedir.TIPO, Pedir.CODEC, (mensaje, contexto) -> MesaDeFrases.pedir((ServerPlayer) contexto.player()))
                .playToServer(Corregir.TIPO, Corregir.CODEC, (mensaje, contexto) ->
                        MesaDeFrases.corregir((ServerPlayer) contexto.player(), mensaje));
    }
}
