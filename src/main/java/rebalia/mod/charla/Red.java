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
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import rebalia.mod.RebaliaMod;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.entidad.AparienciaEnRed;

/** Lo que el servidor y la computadora del jugador se dicen cuando un NPC habla. */
public final class Red {
    /** Si el mensaje cambia, este número también, para que un juego con otra versión del mod no entre a medias. */
    private static final String VERSION = "5";
    /** En {@link Responder}: el jugador cerró la ventana. */
    public static final int CERRAR = -1;

    /** Quien dice una frase. Sin apariencia no es un NPC, y no tiene retrato. */
    public record Hablante(String nombre, String titulo, Optional<Apariencia> apariencia) {
        static final StreamCodec<RegistryFriendlyByteBuf, Hablante> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Hablante::nombre, ByteBufCodecs.STRING_UTF8, Hablante::titulo,
                AparienciaEnRed.CODEC.apply(ByteBufCodecs::optional), Hablante::apariencia, Hablante::new);
    }

    /** @param hablante su lugar en la lista de hablantes */
    public record Frase(int hablante, Component texto) {
        static final StreamCodec<RegistryFriendlyByteBuf, Frase> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Frase::hablante, ComponentSerialization.STREAM_CODEC, Frase::texto, Frase::new);
    }

    /** @param motivo por qué no se puede elegir, si es que no se puede */
    public record Opcion(int numero, Component texto, Optional<Component> motivo) {
        static final StreamCodec<RegistryFriendlyByteBuf, Opcion> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Opcion::numero, ComponentSerialization.STREAM_CODEC, Opcion::texto,
                ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs::optional), Opcion::motivo, Opcion::new);
    }

    /**
     * Algo que se le puede hacer a quien habla, como abrazarlo. Se elige con {@link Responder}, igual que una opción.
     *
     * @param numero siempre desde 1000, así que no se confunde con el de una opción
     * @param id     el de mente/acciones.yml, por si tiene dibujo
     * @param grupo  el lugar de {@link rebalia.mod.mente.AccionDelMenu.Grupo}
     * @param motivo por qué todavía no se puede, si es que no se puede
     */
    public record Accion(int numero, String id, int grupo, Component nombre, Optional<Component> motivo) {
        static final StreamCodec<RegistryFriendlyByteBuf, Accion> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Accion::numero, ByteBufCodecs.STRING_UTF8, Accion::id, ByteBufCodecs.VAR_INT, Accion::grupo,
                ComponentSerialization.STREAM_CODEC, Accion::nombre, ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs::optional), Accion::motivo,
                Accion::new);
    }

    /** Del servidor al jugador: lo que sigue en la charla. Sin frases, solo cambiaron las opciones. */
    public record Mostrar(int turno, List<Hablante> hablantes, List<Frase> frases, List<Opcion> opciones, List<Accion> acciones)
            implements CustomPacketPayload {
        static final Type<Mostrar> TIPO = tipo("mostrar");
        static final StreamCodec<RegistryFriendlyByteBuf, Mostrar> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Mostrar::turno, Hablante.CODEC.apply(ByteBufCodecs.list()), Mostrar::hablantes,
                Frase.CODEC.apply(ByteBufCodecs.list()), Mostrar::frases,
                Opcion.CODEC.apply(ByteBufCodecs.list()), Mostrar::opciones,
                Accion.CODEC.apply(ByteBufCodecs.list()), Mostrar::acciones, Mostrar::new);

        @Override
        public Type<Mostrar> type() {
            return TIPO;
        }
    }

    /** Del servidor al jugador: la charla terminó. */
    public record Terminar() implements CustomPacketPayload {
        static final Type<Terminar> TIPO = tipo("terminar");
        static final StreamCodec<RegistryFriendlyByteBuf, Terminar> CODEC = StreamCodec.unit(new Terminar());

        @Override
        public Type<Terminar> type() {
            return TIPO;
        }
    }

    /** Del jugador al servidor: la opción que eligió. El servidor vuelve a comprobar que se pueda. */
    public record Responder(int turno, int opcion) implements CustomPacketPayload {
        static final Type<Responder> TIPO = tipo("responder");
        static final StreamCodec<RegistryFriendlyByteBuf, Responder> CODEC = StreamCodec.composite(
                ByteBufCodecs.INT, Responder::turno, ByteBufCodecs.INT, Responder::opcion, Responder::new);

        @Override
        public Type<Responder> type() {
            return TIPO;
        }
    }

    /**
     * Del servidor a quienes estén cerca: un NPC dice algo sin que le hablen.
     *
     * @param quien  número de su cuerpo en el mundo
     * @param aQuien el de quien lo escucha, sea un jugador u otro NPC, o {@link #NADIE}
     * @param ticks  cuánto tarda en decirlo
     */
    public record Decir(int quien, int aQuien, int como, int ticks, Component texto) implements CustomPacketPayload {
        public static final int NADIE = -1;
        public static final int FRASE = 0;
        public static final int SALUDO = 1;
        public static final int CHARLA = 2;

        static final Type<Decir> TIPO = tipo("decir");
        static final StreamCodec<RegistryFriendlyByteBuf, Decir> CODEC = StreamCodec.composite(
                ByteBufCodecs.INT, Decir::quien, ByteBufCodecs.INT, Decir::aQuien, ByteBufCodecs.VAR_INT, Decir::como,
                ByteBufCodecs.VAR_INT, Decir::ticks, ComponentSerialization.STREAM_CODEC, Decir::texto, Decir::new);

        @Override
        public Type<Decir> type() {
            return TIPO;
        }
    }

    /**
     * Del servidor a un jugador: cuánto lo quiere ese NPC.
     *
     * @param nivel  de -10 a 10
     * @param flecha 1 si acaba de subir, -1 si bajó, 0 si nada
     */
    public record Corazon(int quien, int nivel, int flecha) implements CustomPacketPayload {
        static final Type<Corazon> TIPO = tipo("corazon");
        static final StreamCodec<RegistryFriendlyByteBuf, Corazon> CODEC = StreamCodec.composite(
                ByteBufCodecs.INT, Corazon::quien, ByteBufCodecs.INT, Corazon::nivel, ByteBufCodecs.INT, Corazon::flecha, Corazon::new);

        @Override
        public Type<Corazon> type() {
            return TIPO;
        }
    }

    /** Quién dibuja la ventana y los globos. En el servidor nadie; en el juego lo pone ClienteRebalia. */
    public static Consumer<Mostrar> alMostrar = mensaje -> { };
    public static Runnable alTerminar = () -> { };
    public static Consumer<Decir> alDecir = mensaje -> { };
    public static Consumer<Corazon> alQuerer = mensaje -> { };

    private Red() {
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> tipo(String nombre) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, nombre));
    }

    public static void registrar(RegisterPayloadHandlersEvent evento) {
        evento.registrar(VERSION)
                .playToClient(Mostrar.TIPO, Mostrar.CODEC, (mensaje, contexto) -> alMostrar.accept(mensaje))
                .playToClient(Terminar.TIPO, Terminar.CODEC, (mensaje, contexto) -> alTerminar.run())
                .playToClient(Decir.TIPO, Decir.CODEC, (mensaje, contexto) -> alDecir.accept(mensaje))
                .playToClient(Corazon.TIPO, Corazon.CODEC, (mensaje, contexto) -> alQuerer.accept(mensaje))
                .playToServer(Responder.TIPO, Responder.CODEC, (mensaje, contexto) ->
                        contestar((ServerPlayer) contexto.player(), mensaje));
    }

    private static void contestar(ServerPlayer jugador, Responder mensaje) {
        boolean vale = RebaliaMod.charlas() != null
                && RebaliaMod.charlas().contestar(jugador, mensaje.turno(), mensaje.opcion());
        if (!vale && mensaje.opcion() != CERRAR) {
            // Su ventana se quedaría esperando.
            PacketDistributor.sendToPlayer(jugador, new Terminar());
        }
    }
}
