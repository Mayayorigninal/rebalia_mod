package rebalia.mod.social;

import java.util.List;
import java.util.Optional;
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
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.entidad.AparienciaEnRed;

/** Lo que se ve y se hace en la red social del celular. Publicar va por {@link RedDeFotos.Empezar}, con foto, con video o sin nada. */
public final class RedSocial {
    private static final String VERSION = "1";
    /** Cuántas publicaciones llegan cada vez. */
    public static final int POR_HOJA = 20;
    public static final int LARGO_DEL_COMENTARIO = 200;

    /** Con qué se puede reaccionar. El orden viaja por la red y se guarda: lo nuevo va al final. */
    public enum Reaccion { ME_GUSTA, ME_ENCANTA, RISA, ASOMBRO, TRISTE, ENOJO }

    /** De quién se quieren ver publicaciones. El orden viaja por la red. */
    public enum Quienes { TODOS, JUGADORES, VECINOS }

    // ---- Del jugador al servidor ----

    /**
     * Contesta {@link Muro}.
     *
     * @param antesDe la última que ya se ve, para traer las que siguen, o 0 para las más nuevas
     * @param quienes el lugar de su {@link Quienes}
     */
    public record PedirMuro(int antesDe, int quienes) implements CustomPacketPayload {
        static final Type<PedirMuro> TIPO = tipo("pedir_muro");
        public static final StreamCodec<RegistryFriendlyByteBuf, PedirMuro> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, PedirMuro::antesDe, ByteBufCodecs.VAR_INT, PedirMuro::quienes, PedirMuro::new);

        @Override
        public Type<PedirMuro> type() {
            return TIPO;
        }
    }

    /** @param reaccion el lugar de su {@link Reaccion}, o -1 para quitar la que había. Contesta {@link Cambio} */
    public record Reaccionar(int publicacion, int reaccion) implements CustomPacketPayload {
        static final Type<Reaccionar> TIPO = tipo("reaccionar");
        public static final StreamCodec<RegistryFriendlyByteBuf, Reaccionar> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT,
                Reaccionar::publicacion, ByteBufCodecs.INT, Reaccionar::reaccion, Reaccionar::new);

        @Override
        public Type<Reaccionar> type() {
            return TIPO;
        }
    }

    /** Con el texto vacío solo pide los comentarios. Contesta {@link Comentarios}, y {@link Cambio} si agregó uno. */
    public record Comentar(int publicacion, String texto) implements CustomPacketPayload {
        static final Type<Comentar> TIPO = tipo("comentar");
        public static final StreamCodec<RegistryFriendlyByteBuf, Comentar> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT,
                Comentar::publicacion, ByteBufCodecs.stringUtf8(LARGO_DEL_COMENTARIO), Comentar::texto, Comentar::new);

        @Override
        public Type<Comentar> type() {
            return TIPO;
        }
    }

    /** @param comentario cuál, o 0 para borrar la publicación entera */
    public record Borrar(int publicacion, int comentario) implements CustomPacketPayload {
        static final Type<Borrar> TIPO = tipo("borrar");
        public static final StreamCodec<RegistryFriendlyByteBuf, Borrar> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT,
                Borrar::publicacion, ByteBufCodecs.VAR_INT, Borrar::comentario, Borrar::new);

        @Override
        public Type<Borrar> type() {
            return TIPO;
        }
    }

    // ---- Del servidor al jugador ----

    /**
     * Lo que trae una foto o un video, para saber qué dibujar antes de bajarlo.
     *
     * @param album      lo que se pide en {@link RedDeFotos.Traer}, o 0 si no hay foto
     * @param cuadros    1 si es una foto, más si es un video
     * @param porSegundo cuántos cuadros por segundo, o 0
     * @param peso       cuántos bytes hay que bajar para verla entera
     */
    public record Adjunto(int album, int cuadros, int porSegundo, int ancho, int alto, int peso) {
        public static final Adjunto NINGUNO = new Adjunto(0, 0, 0, 0, 0, 0);
        static final StreamCodec<RegistryFriendlyByteBuf, Adjunto> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Adjunto::album,
                ByteBufCodecs.VAR_INT, Adjunto::cuadros, ByteBufCodecs.VAR_INT, Adjunto::porSegundo, ByteBufCodecs.VAR_INT, Adjunto::ancho,
                ByteBufCodecs.VAR_INT, Adjunto::alto, ByteBufCodecs.VAR_INT, Adjunto::peso, Adjunto::new);
    }

    /**
     * Quién lo escribió y hace cuánto.
     *
     * @param quien el jugador, o {@link RedDeFotos#PARA_TODOS} si es un vecino
     * @param cara  cómo se ve ese vecino. Vacío si es un jugador: con esto se sabe quién es quién y se pueden ocultar los vecinos
     * @param hace  en segundos de verdad, no del mundo
     */
    public record Firma(UUID quien, String nombre, Optional<Apariencia> cara, long hace) {
        static final StreamCodec<RegistryFriendlyByteBuf, Firma> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Firma::quien,
                ByteBufCodecs.STRING_UTF8, Firma::nombre, ByteBufCodecs.optional(AparienciaEnRed.CODEC), Firma::cara, ByteBufCodecs.VAR_LONG, Firma::hace, Firma::new);
    }

    /**
     * @param reacciones  cuántas hay de cada {@link Reaccion}, en su orden
     * @param mia         la de quien mira, o -1
     * @param comentarios los de jugadores
     * @param deVecinos   los de vecinos, que se cuentan aparte para poder ocultarlos
     */
    public record Cuentas(List<Integer> reacciones, int mia, int comentarios, int deVecinos) {
        static final StreamCodec<RegistryFriendlyByteBuf, Cuentas> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()),
                Cuentas::reacciones, ByteBufCodecs.INT, Cuentas::mia, ByteBufCodecs.VAR_INT, Cuentas::comentarios,
                ByteBufCodecs.VAR_INT, Cuentas::deVecinos, Cuentas::new);
    }

    /** @param sePuedeBorrar si es suya, o si administra el servidor */
    public record Publicacion(int id, Firma firma, String texto, Adjunto adjunto, Cuentas cuentas, boolean sePuedeBorrar) {
        static final StreamCodec<RegistryFriendlyByteBuf, Publicacion> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Publicacion::id,
                Firma.CODEC, Publicacion::firma, ByteBufCodecs.STRING_UTF8, Publicacion::texto, Adjunto.CODEC, Publicacion::adjunto,
                Cuentas.CODEC, Publicacion::cuentas, ByteBufCodecs.BOOL, Publicacion::sePuedeBorrar, Publicacion::new);
    }

    /**
     * De la más nueva a la más vieja.
     *
     * @param encendida false si quien administra la apagó en ajustes.toml
     * @param antesDe   lo que se pidió: con 0 reemplaza a lo que había y con otro número va después
     */
    public record Muro(boolean encendida, int antesDe, List<Publicacion> publicaciones, boolean hayMas) implements CustomPacketPayload {
        static final Type<Muro> TIPO = tipo("muro");
        public static final StreamCodec<RegistryFriendlyByteBuf, Muro> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Muro::encendida,
                ByteBufCodecs.VAR_INT, Muro::antesDe, Publicacion.CODEC.apply(ByteBufCodecs.list()), Muro::publicaciones,
                ByteBufCodecs.BOOL, Muro::hayMas, Muro::new);

        @Override
        public Type<Muro> type() {
            return TIPO;
        }
    }

    /** Cómo quedó una publicación. */
    public record Cambio(Publicacion publicacion) implements CustomPacketPayload {
        static final Type<Cambio> TIPO = tipo("cambio");
        public static final StreamCodec<RegistryFriendlyByteBuf, Cambio> CODEC =
                StreamCodec.composite(Publicacion.CODEC, Cambio::publicacion, Cambio::new);

        @Override
        public Type<Cambio> type() {
            return TIPO;
        }
    }

    /** Esa publicación ya no existe. */
    public record SeFue(int publicacion) implements CustomPacketPayload {
        static final Type<SeFue> TIPO = tipo("se_fue");
        public static final StreamCodec<RegistryFriendlyByteBuf, SeFue> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, SeFue::publicacion, SeFue::new);

        @Override
        public Type<SeFue> type() {
            return TIPO;
        }
    }

    public record Comentario(int id, Firma firma, String texto, boolean sePuedeBorrar) {
        static final StreamCodec<RegistryFriendlyByteBuf, Comentario> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Comentario::id,
                Firma.CODEC, Comentario::firma, ByteBufCodecs.STRING_UTF8, Comentario::texto, ByteBufCodecs.BOOL, Comentario::sePuedeBorrar, Comentario::new);
    }

    /** Del más viejo al más nuevo. */
    public record Comentarios(int publicacion, List<Comentario> todos) implements CustomPacketPayload {
        static final Type<Comentarios> TIPO = tipo("comentarios");
        public static final StreamCodec<RegistryFriendlyByteBuf, Comentarios> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT,
                Comentarios::publicacion, Comentario.CODEC.apply(ByteBufCodecs.list()), Comentarios::todos, Comentarios::new);

        @Override
        public Type<Comentarios> type() {
            return TIPO;
        }
    }

    /**
     * Alguien reaccionó a lo suyo o lo comentó. Suena el tono de mensaje.
     *
     * @param reaccion su lugar, o -1 si fue un comentario
     * @param texto    el comentario, o vacío
     */
    public record Novedad(int publicacion, String de, int reaccion, String texto) implements CustomPacketPayload {
        static final Type<Novedad> TIPO = tipo("novedad");
        public static final StreamCodec<RegistryFriendlyByteBuf, Novedad> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Novedad::publicacion,
                ByteBufCodecs.STRING_UTF8, Novedad::de, ByteBufCodecs.INT, Novedad::reaccion, ByteBufCodecs.STRING_UTF8, Novedad::texto, Novedad::new);

        @Override
        public Type<Novedad> type() {
            return TIPO;
        }
    }

    /** Quién lo recibe en la computadora del jugador. En el servidor nadie; en el juego lo pone ClienteRebalia. */
    public static Consumer<CustomPacketPayload> alLlegar = mensaje -> { };

    private RedSocial() {
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> tipo(String nombre) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, "social/" + nombre));
    }

    public static void registrar(RegisterPayloadHandlersEvent evento) {
        evento.registrar(VERSION)
                .playToServer(PedirMuro.TIPO, PedirMuro.CODEC, (mensaje, contexto) ->
                        Publicador.muro((ServerPlayer) contexto.player(), mensaje.antesDe(), mensaje.quienes()))
                .playToServer(Reaccionar.TIPO, Reaccionar.CODEC, (mensaje, contexto) ->
                        Publicador.reaccionar((ServerPlayer) contexto.player(), mensaje.publicacion(), mensaje.reaccion()))
                .playToServer(Comentar.TIPO, Comentar.CODEC, (mensaje, contexto) ->
                        Publicador.comentar((ServerPlayer) contexto.player(), mensaje.publicacion(), mensaje.texto()))
                .playToServer(Borrar.TIPO, Borrar.CODEC, (mensaje, contexto) ->
                        Publicador.borrar((ServerPlayer) contexto.player(), mensaje.publicacion(), mensaje.comentario()))
                .playToClient(Muro.TIPO, Muro.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(Cambio.TIPO, Cambio.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(SeFue.TIPO, SeFue.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(Comentarios.TIPO, Comentarios.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(Novedad.TIPO, Novedad.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje));
    }
}
