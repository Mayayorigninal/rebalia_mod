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
import rebalia.mod.mente.Perfil;

/** Lo que se sabe de un vecino al hablarle, y lo que se han dicho antes. */
public final class RedDeVecinos {
    private static final String VERSION = "2";

    /**
     * Un dato de quien habla. Ver {@link Perfil.Dato}.
     *
     * @param icono   «trabajo», «humor_contento», «humor_normal», «humor_triste», «humor_enojado», «humor_asustado», «humor_apenado»,
     *                «humor_sorprendido», «personalidad», «edad», «pareja», «soltero», «familia», «fe» o «trato»
     * @param siempre si se lee sin tocar nada; si no, es un símbolo que dice «texto» y «detalle» al ponerle el ratón encima
     */
    public record Dato(String icono, boolean siempre, String texto, List<String> detalle) {
        static final StreamCodec<RegistryFriendlyByteBuf, Dato> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Dato::icono, ByteBufCodecs.BOOL, Dato::siempre, ByteBufCodecs.STRING_UTF8, Dato::texto,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Dato::detalle, Dato::new);

        static Dato de(Perfil.Dato uno) {
            return new Dato(uno.icono(), uno.siempre(), uno.texto(), uno.detalle());
        }
    }

    /**
     * Del servidor al jugador, después de cada {@link Red.Mostrar}: su humor puede cambiar a media charla.
     *
     * @param clave  con la que se pide su {@link Historial}
     * @param cuerpo su número en el mundo, el mismo de {@link Red.Corazon}, o -1 si está lejos
     * @param datos  en el orden en que se enseñan
     * @param ocurrido lo que pasó de verdad antes de lo que ahora dice, como «Abrazaste a Marta». No es diálogo: se enseña aparte
     */
    public record DeQuien(int turno, String clave, int cuerpo, String nombre, List<Dato> datos, List<Component> ocurrido) implements CustomPacketPayload {
        static final Type<DeQuien> TIPO = tipo("de_quien");
        static final StreamCodec<RegistryFriendlyByteBuf, DeQuien> CODEC = StreamCodec.composite(
                ByteBufCodecs.INT, DeQuien::turno, ByteBufCodecs.STRING_UTF8, DeQuien::clave, ByteBufCodecs.INT, DeQuien::cuerpo,
                ByteBufCodecs.STRING_UTF8, DeQuien::nombre, Dato.CODEC.apply(ByteBufCodecs.list()), DeQuien::datos,
                ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list()), DeQuien::ocurrido, DeQuien::new);

        @Override
        public Type<DeQuien> type() {
            return TIPO;
        }
    }

    /** Del jugador al servidor: lo que he hablado con ese personaje, o con quiénes he hablado si va "". */
    public record PedirHistorial(String clave) implements CustomPacketPayload {
        static final Type<PedirHistorial> TIPO = tipo("pedir_historial");
        static final StreamCodec<RegistryFriendlyByteBuf, PedirHistorial> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(200), PedirHistorial::clave, PedirHistorial::new);

        @Override
        public Type<PedirHistorial> type() {
            return TIPO;
        }
    }

    /** @param cuando «Hoy, 8:05», la última vez que hablaron */
    public record Conocido(String clave, String nombre, String cuando, int lineas) {
        static final StreamCodec<RegistryFriendlyByteBuf, Conocido> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Conocido::clave, ByteBufCodecs.STRING_UTF8, Conocido::nombre, ByteBufCodecs.STRING_UTF8, Conocido::cuando,
                ByteBufCodecs.VAR_INT, Conocido::lineas, Conocido::new);
    }

    /** Del servidor al jugador: con quiénes ha hablado, primero el más reciente. */
    public record Conocidos(List<Conocido> todos) implements CustomPacketPayload {
        static final Type<Conocidos> TIPO = tipo("conocidos");
        static final StreamCodec<RegistryFriendlyByteBuf, Conocidos> CODEC = StreamCodec.composite(
                Conocido.CODEC.apply(ByteBufCodecs.list()), Conocidos::todos, Conocidos::new);

        @Override
        public Type<Conocidos> type() {
            return TIPO;
        }
    }

    /**
     * @param tipo   «jugador», «dicho», «rumor» si algo de lo que dice se lo contaron, o «evento» si no lo dijo nadie: pasó
     * @param quien  quién la dijo, o "" si fue el jugador o es un evento
     * @param texto  el rumor y el evento ya traen su color, y en {@code Style.getInsertion()} llevan {@link Formato#RUMOR} o {@link Formato#EVENTO}
     * @param trozos para corregirla con {@link RedDeFrases.Corregir}. Vacía si no se puede, o si ese jugador no tiene permiso
     * @param estaba cómo se sentía al decirla: «humor_…», «personalidad», «tono», «trato» y, solo para quien puede editar, «porque». Vacía si no se sabe
     */
    public record Linea(String tipo, String quien, String cuando, Component texto, List<RedDeFrases.Trozo> trozos, List<Dato> estaba) {
        static final StreamCodec<RegistryFriendlyByteBuf, Linea> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Linea::tipo, ByteBufCodecs.STRING_UTF8, Linea::quien, ByteBufCodecs.STRING_UTF8, Linea::cuando, ComponentSerialization.STREAM_CODEC, Linea::texto,
                RedDeFrases.Trozo.CODEC.apply(ByteBufCodecs.list()), Linea::trozos, Dato.CODEC.apply(ByteBufCodecs.list()), Linea::estaba, Linea::new);
    }

    /** Del servidor al jugador: lo que se han dicho, de lo más viejo a lo más nuevo. */
    public record Historial(String clave, String nombre, List<Linea> lineas) implements CustomPacketPayload {
        static final Type<Historial> TIPO = tipo("historial");
        static final StreamCodec<RegistryFriendlyByteBuf, Historial> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Historial::clave, ByteBufCodecs.STRING_UTF8, Historial::nombre,
                Linea.CODEC.apply(ByteBufCodecs.list()), Historial::lineas, Historial::new);

        @Override
        public Type<Historial> type() {
            return TIPO;
        }
    }

    /** Quién lo dibuja. En el servidor nadie; en el juego lo pone ClienteRebalia. */
    public static Consumer<DeQuien> alSaberDeQuien = mensaje -> { };
    public static Consumer<Conocidos> alVerConocidos = mensaje -> { };
    public static Consumer<Historial> alVerHistorial = mensaje -> { };

    private RedDeVecinos() {
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> tipo(String nombre) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, nombre));
    }

    public static void registrar(RegisterPayloadHandlersEvent evento) {
        evento.registrar(VERSION)
                .playToClient(DeQuien.TIPO, DeQuien.CODEC, (mensaje, contexto) -> alSaberDeQuien.accept(mensaje))
                .playToClient(Conocidos.TIPO, Conocidos.CODEC, (mensaje, contexto) -> alVerConocidos.accept(mensaje))
                .playToClient(Historial.TIPO, Historial.CODEC, (mensaje, contexto) -> alVerHistorial.accept(mensaje))
                .playToServer(PedirHistorial.TIPO, PedirHistorial.CODEC, (mensaje, contexto) ->
                        Recordador.pedir((ServerPlayer) contexto.player(), mensaje.clave()));
    }
}
