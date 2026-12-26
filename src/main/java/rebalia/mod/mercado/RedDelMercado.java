package rebalia.mod.mercado;

import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.VarLong;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import rebalia.mod.RebaliaMod;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.entidad.AparienciaEnRed;

/** Lo que el servidor y la computadora del jugador se dicen en una tienda o en el cajero. */
public final class RedDelMercado {
    /** Si un mensaje cambia, este número también. */
    private static final String VERSION = "1";
    private static final StreamCodec<ByteBuf, List<Integer>> NUMEROS = ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list());
    private static final StreamCodec<ByteBuf, List<String>> NOMBRES = ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list());

    /** Lo que se puede pedir al cajero. */
    public enum Orden {
        DEPOSITAR, RETIRAR,
        /** Sus monedas, por las menos que valgan lo mismo. */
        JUNTAR,
        /** Una de ese tier, por las del tier de abajo. */
        PARTIR,
        MANDAR
    }

    /**
     * @param nota   lo que contesta a lo último que se pidió, o vacío
     * @param sePudo si la nota es buena noticia
     */
    public record Nota(Component nota, boolean sePudo) {
        public static final Nota NINGUNA = new Nota("", true);
        static final StreamCodec<RegistryFriendlyByteBuf, Nota> CODEC = StreamCodec.composite(ComponentSerialization.STREAM_CODEC, Nota::nota,
                ByteBufCodecs.BOOL, Nota::sePudo, Nota::new);

        public Nota(String nota, boolean sePudo) {
            this(Component.literal(nota), sePudo);
        }

        public boolean dice() {
            return !nota.getString().isEmpty();
        }
    }

    /**
     * @param objeto   uno solo
     * @param cantidad cuántos van por ese precio
     * @param quedan veces, o -1 si no se acaba
     * @param puede  cuántas veces le alcanza ahora al jugador
     * @param motivo por qué no se ofrece, si es que no
     */
    public record Oferta(String clave, boolean seVende, ItemStack objeto, int cantidad, long precio, int quedan, int puede,
                         Optional<Component> motivo) {
        static final StreamCodec<RegistryFriendlyByteBuf, Oferta> CODEC = StreamCodec.of((salida, una) -> {
            salida.writeUtf(una.clave);
            salida.writeBoolean(una.seVende);
            ItemStack.STREAM_CODEC.encode(salida, una.objeto);
            salida.writeVarInt(una.cantidad);
            salida.writeVarLong(una.precio);
            salida.writeInt(una.quedan);
            salida.writeVarInt(una.puede);
            ComponentSerialization.OPTIONAL_STREAM_CODEC.encode(salida, una.motivo);
        }, entrada -> new Oferta(entrada.readUtf(), entrada.readBoolean(), ItemStack.STREAM_CODEC.decode(entrada), entrada.readVarInt(),
                entrada.readVarLong(), entrada.readInt(), entrada.readVarInt(), ComponentSerialization.OPTIONAL_STREAM_CODEC.decode(entrada)));
    }

    /**
     * Del servidor al jugador: lo que hay en la tienda. Llega otra vez cada que algo cambia.
     *
     * @param porPagarle cuánto le puede pagar todavía hoy, o -1 si no hay tope
     * @param abre       si acaba de abrirla. Si no, y el jugador ya la cerró, no se vuelve a abrir
     */
    public record VerTienda(String nombre, String quien, Optional<Apariencia> apariencia, List<Oferta> ofertas, long encima, long saldo,
                            long porPagarle, Nota nota, boolean abre) implements CustomPacketPayload {
        static final Type<VerTienda> TIPO = tipo("ver_tienda");
        static final StreamCodec<RegistryFriendlyByteBuf, VerTienda> CODEC = StreamCodec.of((salida, una) -> {
            salida.writeUtf(una.nombre);
            salida.writeUtf(una.quien);
            AparienciaEnRed.CODEC.apply(ByteBufCodecs::optional).encode(salida, una.apariencia);
            Oferta.CODEC.apply(ByteBufCodecs.list()).encode(salida, una.ofertas);
            salida.writeVarLong(una.encima);
            salida.writeVarLong(una.saldo);
            salida.writeLong(una.porPagarle);
            Nota.CODEC.encode(salida, una.nota);
            salida.writeBoolean(una.abre);
        }, entrada -> new VerTienda(entrada.readUtf(), entrada.readUtf(), AparienciaEnRed.CODEC.apply(ByteBufCodecs::optional).decode(entrada),
                Oferta.CODEC.apply(ByteBufCodecs.list()).decode(entrada), entrada.readVarLong(), entrada.readVarLong(), entrada.readLong(),
                Nota.CODEC.decode(entrada), entrada.readBoolean()));

        @Override
        public Type<VerTienda> type() {
            return TIPO;
        }
    }

    /**
     * Del servidor al jugador: lo que tiene.
     *
     * @param monedas   cuántas lleva encima de cada tier
     * @param conocidos a quién le puede mandar
     * @param abre      si acaba de abrirlo
     */
    public record VerCajero(List<Integer> monedas, long encima, long saldo, List<String> conocidos, Nota nota,
                            boolean abre) implements CustomPacketPayload {
        static final Type<VerCajero> TIPO = tipo("ver_cajero");
        static final StreamCodec<RegistryFriendlyByteBuf, VerCajero> CODEC = StreamCodec.of((salida, uno) -> {
            NUMEROS.encode(salida, uno.monedas);
            VarLong.write(salida, uno.encima);
            VarLong.write(salida, uno.saldo);
            NOMBRES.encode(salida, uno.conocidos);
            Nota.CODEC.encode(salida, uno.nota);
            salida.writeBoolean(uno.abre);
        }, entrada -> new VerCajero(NUMEROS.decode(entrada), VarLong.read(entrada), VarLong.read(entrada), NOMBRES.decode(entrada),
                Nota.CODEC.decode(entrada), entrada.readBoolean()));

        @Override
        public Type<VerCajero> type() {
            return TIPO;
        }
    }

    /** De cualquiera de los dos: la ventana se cerró. */
    public record Cerrar() implements CustomPacketPayload {
        static final Type<Cerrar> TIPO = tipo("cerrar_mercado");
        static final StreamCodec<ByteBuf, Cerrar> CODEC = StreamCodec.unit(new Cerrar());

        @Override
        public Type<Cerrar> type() {
            return TIPO;
        }
    }

    /**
     * Del jugador al servidor: comprar o vender.
     *
     * @param precio el que vio. Si cambió mientras tanto, no se hace
     */
    public record Tratar(String clave, int veces, long precio) implements CustomPacketPayload {
        static final Type<Tratar> TIPO = tipo("tratar");
        static final StreamCodec<ByteBuf, Tratar> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Tratar::clave,
                ByteBufCodecs.VAR_INT, Tratar::veces, ByteBufCodecs.VAR_LONG, Tratar::precio, Tratar::new);

        @Override
        public Type<Tratar> type() {
            return TIPO;
        }
    }

    /** Del jugador al servidor: algo del cajero. */
    public record UsarCajero(int orden, long cantidad, String para) implements CustomPacketPayload {
        static final Type<UsarCajero> TIPO = tipo("usar_cajero");
        static final StreamCodec<ByteBuf, UsarCajero> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, UsarCajero::orden,
                ByteBufCodecs.VAR_LONG, UsarCajero::cantidad, ByteBufCodecs.stringUtf8(40), UsarCajero::para, UsarCajero::new);

        @Override
        public Type<UsarCajero> type() {
            return TIPO;
        }
    }

    /** Quién dibuja las ventanas. En el servidor nadie; en el juego lo pone ClienteRebalia. */
    public static Consumer<VerTienda> alVerTienda = mensaje -> { };
    public static Consumer<VerCajero> alVerCajero = mensaje -> { };
    public static Runnable alCerrar = () -> { };

    private RedDelMercado() {
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> tipo(String nombre) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, nombre));
    }

    public static void registrar(RegisterPayloadHandlersEvent evento) {
        evento.registrar(VERSION)
                .playToClient(VerTienda.TIPO, VerTienda.CODEC, (mensaje, contexto) -> alVerTienda.accept(mensaje))
                .playToClient(VerCajero.TIPO, VerCajero.CODEC, (mensaje, contexto) -> alVerCajero.accept(mensaje))
                .playToServer(Tratar.TIPO, Tratar.CODEC, (mensaje, contexto) ->
                        enElMercado((ServerPlayer) contexto.player(), (mercado, jugador) -> mercado.tratar(jugador, mensaje)))
                .playToServer(UsarCajero.TIPO, UsarCajero.CODEC, (mensaje, contexto) ->
                        enElMercado((ServerPlayer) contexto.player(), (mercado, jugador) -> mercado.usarCajero(jugador, mensaje)))
                .playBidirectional(Cerrar.TIPO, Cerrar.CODEC, (mensaje, contexto) -> {
                    if (contexto.player() instanceof ServerPlayer suyo) {
                        enElMercado(suyo, Mercado::cerrar);
                    } else {
                        alCerrar.run();
                    }
                });
    }

    private static void enElMercado(ServerPlayer jugador, BiConsumer<Mercado, ServerPlayer> hacer) {
        if (RebaliaMod.mercado() != null) {
            hacer.accept(RebaliaMod.mercado(), jugador);
        }
    }
}
