package rebalia.mod.celular;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import rebalia.mod.RebaliaMod;

/**
 * Lo que el celular y el servidor se dicen. El celular solo enseña lo que le llega y contesta con números: qué se puede hacer con
 * lo que se mira lo decide el servidor, así que una opción nueva no cambia nada aquí ni en la pantalla.
 */
public final class RedDelCelular {
    private static final String VERSION = "2";

    // ---- Del jugador al servidor ----

    /** Qué quiere ver. El orden viaja por la red. */
    public enum Aplicacion { CAMINOS, VECINOS, CASAS, AVISOS, MAPA }

    /** Abre o actualiza una aplicación. Contesta {@link Trazo}, {@link Vecinos}, {@link Casas}, {@link Avisos} o {@link Mapa}. */
    public record Pedir(int aplicacion) implements CustomPacketPayload {
        static final Type<Pedir> TIPO = tipo("pedir");
        public static final StreamCodec<RegistryFriendlyByteBuf, Pedir> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Pedir::aplicacion, Pedir::new);

        @Override
        public Type<Pedir> type() {
            return TIPO;
        }
    }

    /** Una foto a lo que está mirando. El servidor ve qué es y contesta {@link Visto}. */
    public record Foto() implements CustomPacketPayload {
        static final Type<Foto> TIPO = tipo("foto");
        public static final StreamCodec<RegistryFriendlyByteBuf, Foto> CODEC = StreamCodec.unit(new Foto());

        @Override
        public Type<Foto> type() {
            return TIPO;
        }
    }

    /** Escogió una opción de esa foto. «dato» es lo que escribió, o el id del vecino que eligió. */
    public record Elegir(int foto, int opcion, String dato) implements CustomPacketPayload {
        static final Type<Elegir> TIPO = tipo("elegir");
        public static final StreamCodec<RegistryFriendlyByteBuf, Elegir> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Elegir::foto,
                ByteBufCodecs.VAR_INT, Elegir::opcion, ByteBufCodecs.stringUtf8(100), Elegir::dato, Elegir::new);

        @Override
        public Type<Elegir> type() {
            return TIPO;
        }
    }

    /** Qué hacer con los caminos. El orden viaja por la red. */
    public enum Paso { GRABAR, TERMINAR, CANCELAR, DESHACER, VER, OCULTAR }

    /** Marcar caminos caminando. «dato» es el nombre del lugar donde empieza o termina, y casi siempre va vacío. Contesta {@link Trazo}. */
    public record Trazar(int paso, String dato) implements CustomPacketPayload {
        static final Type<Trazar> TIPO = tipo("trazar");
        public static final StreamCodec<RegistryFriendlyByteBuf, Trazar> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Trazar::paso,
                ByteBufCodecs.stringUtf8(100), Trazar::dato, Trazar::new);

        @Override
        public Type<Trazar> type() {
            return TIPO;
        }
    }

    /** Qué hacer con un vecino. El orden viaja por la red. */
    public enum ConVecino { RUTINA, EDITAR, IR }

    /** RUTINA contesta {@link Rutina}; EDITAR abre la ventana del editor; IR lleva al jugador con él, solo si administra el servidor. */
    public record HacerCon(String npc, int que) implements CustomPacketPayload {
        static final Type<HacerCon> TIPO = tipo("hacer_con");
        public static final StreamCodec<RegistryFriendlyByteBuf, HacerCon> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(100), HacerCon::npc,
                ByteBufCodecs.VAR_INT, HacerCon::que, HacerCon::new);

        @Override
        public Type<HacerCon> type() {
            return TIPO;
        }
    }

    /** Para la aplicación del banco. Contesta {@link Banco}. */
    public record PedirBanco() implements CustomPacketPayload {
        static final Type<PedirBanco> TIPO = tipo("pedir_banco");
        public static final StreamCodec<RegistryFriendlyByteBuf, PedirBanco> CODEC = StreamCodec.unit(new PedirBanco());

        @Override
        public Type<PedirBanco> type() {
            return TIPO;
        }
    }

    /** De su cuenta a la de otro. Contesta {@link Banco} con lo que pasó. */
    public record MandarDinero(String para, long cantidad) implements CustomPacketPayload {
        static final Type<MandarDinero> TIPO = tipo("mandar_dinero");
        public static final StreamCodec<RegistryFriendlyByteBuf, MandarDinero> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(40),
                MandarDinero::para, ByteBufCodecs.VAR_LONG, MandarDinero::cantidad, MandarDinero::new);

        @Override
        public Type<MandarDinero> type() {
            return TIPO;
        }
    }

    // ---- Del servidor al jugador ----

    /**
     * Prende la pantalla. Llega al usar el celular.
     *
     * @param edita si puede usar el modo edición. Si no, esas aplicaciones no se enseñan aunque lo haya elegido
     */
    public record Abrir(boolean edita) implements CustomPacketPayload {
        static final Type<Abrir> TIPO = tipo("abrir");
        public static final StreamCodec<RegistryFriendlyByteBuf, Abrir> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Abrir::edita, Abrir::new);

        @Override
        public Type<Abrir> type() {
            return TIPO;
        }
    }

    /**
     * Su cuenta. Las cantidades ya vienen escritas, como «1,200 monedas».
     *
     * @param saldo   lo que tiene en su cuenta, que es lo que se puede mandar
     * @param encima  lo que lleva en monedas
     * @param dicho   qué pasó con lo último que pidió, o vacío
     */
    public record Banco(long saldo, String enLaCuenta, String encima, String dicho, boolean esError) implements CustomPacketPayload {
        static final Type<Banco> TIPO = tipo("banco");
        public static final StreamCodec<RegistryFriendlyByteBuf, Banco> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_LONG, Banco::saldo,
                ByteBufCodecs.STRING_UTF8, Banco::enLaCuenta, ByteBufCodecs.STRING_UTF8, Banco::encima, ByteBufCodecs.STRING_UTF8, Banco::dicho,
                ByteBufCodecs.BOOL, Banco::esError, Banco::new);

        @Override
        public Type<Banco> type() {
            return TIPO;
        }
    }

    /** Qué hay que dar junto con una opción. El orden viaja por la red. */
    public enum Pide { NADA, TEXTO, VECINO, CONFIRMAR }

    /**
     * Algo que se puede hacer con lo que salió en la foto.
     *
     * @param numero   lo que se contesta en {@link Elegir}
     * @param pide     el lugar de su {@link Pide}
     * @param sugerido lo que ya viene escrito, si pide un texto
     */
    public record Opcion(int numero, String etiqueta, int pide, String sugerido) {
        static final StreamCodec<RegistryFriendlyByteBuf, Opcion> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Opcion::numero,
                ByteBufCodecs.STRING_UTF8, Opcion::etiqueta, ByteBufCodecs.VAR_INT, Opcion::pide, ByteBufCodecs.STRING_UTF8, Opcion::sugerido, Opcion::new);
    }

    /** Lo que se entendió de la foto. Los avisos son lo que conviene arreglar. */
    public record Visto(int foto, String titulo, List<String> renglones, List<String> avisos, List<Opcion> opciones) implements CustomPacketPayload {
        static final Type<Visto> TIPO = tipo("visto");
        public static final StreamCodec<RegistryFriendlyByteBuf, Visto> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Visto::foto,
                ByteBufCodecs.STRING_UTF8, Visto::titulo, textos(), Visto::renglones, textos(), Visto::avisos,
                Opcion.CODEC.apply(ByteBufCodecs.list()), Visto::opciones, Visto::new);

        @Override
        public Type<Visto> type() {
            return TIPO;
        }
    }

    /**
     * Cómo va el camino que está marcando.
     *
     * @param viendo   si los caminos se dibujan en el mundo
     * @param grabando si lo que camina queda grabado
     * @param dicho    qué pasó con lo último que pidió, o vacío
     */
    public record Trazo(boolean viendo, boolean grabando, String dicho, boolean esError) implements CustomPacketPayload {
        static final Type<Trazo> TIPO = tipo("trazo");
        public static final StreamCodec<RegistryFriendlyByteBuf, Trazo> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Trazo::viendo,
                ByteBufCodecs.BOOL, Trazo::grabando, ByteBufCodecs.STRING_UTF8, Trazo::dicho, ByteBufCodecs.BOOL, Trazo::esError, Trazo::new);

        @Override
        public Type<Trazo> type() {
            return TIPO;
        }
    }

    /**
     * @param haciendo como se lee bajo su nombre: «Panadera, va a comer»
     * @param vive     cómo se llama su casa, o vacío
     * @param aCuanto  a cuántos bloques está del jugador, o -1 si está en otro mundo
     */
    public record Vecino(String id, String nombre, String haciendo, String vive, String trabaja, int aCuanto) {
        static final StreamCodec<RegistryFriendlyByteBuf, Vecino> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Vecino::id,
                ByteBufCodecs.STRING_UTF8, Vecino::nombre, ByteBufCodecs.STRING_UTF8, Vecino::haciendo, ByteBufCodecs.STRING_UTF8, Vecino::vive,
                ByteBufCodecs.STRING_UTF8, Vecino::trabaja, ByteBufCodecs.INT, Vecino::aCuanto, Vecino::new);
    }

    /** Todos, del más cercano al más lejano. */
    public record Vecinos(List<Vecino> todos) implements CustomPacketPayload {
        static final Type<Vecinos> TIPO = tipo("vecinos");
        public static final StreamCodec<RegistryFriendlyByteBuf, Vecinos> CODEC =
                StreamCodec.composite(Vecino.CODEC.apply(ByteBufCodecs.list()), Vecinos::todos, Vecinos::new);

        @Override
        public Type<Vecinos> type() {
            return TIPO;
        }
    }

    /** @param ahora si es lo que le toca en este momento */
    public record Rato(String hora, String que, String donde, boolean ahora) {
        static final StreamCodec<RegistryFriendlyByteBuf, Rato> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Rato::hora,
                ByteBufCodecs.STRING_UTF8, Rato::que, ByteBufCodecs.STRING_UTF8, Rato::donde, ByteBufCodecs.BOOL, Rato::ahora, Rato::new);
    }

    /** Lo que hace hoy un vecino. */
    public record Rutina(String npc, String nombre, List<Rato> ratos) implements CustomPacketPayload {
        static final Type<Rutina> TIPO = tipo("rutina");
        public static final StreamCodec<RegistryFriendlyByteBuf, Rutina> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Rutina::npc,
                ByteBufCodecs.STRING_UTF8, Rutina::nombre, Rato.CODEC.apply(ByteBufCodecs.list()), Rutina::ratos, Rutina::new);

        @Override
        public Type<Rutina> type() {
            return TIPO;
        }
    }

    /** @param viven los nombres de quienes duermen ahí */
    public record UnaCasa(String id, String nombre, int camas, List<String> viven, List<String> trabajan, int aCuanto) {
        static final StreamCodec<RegistryFriendlyByteBuf, UnaCasa> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, UnaCasa::id,
                ByteBufCodecs.STRING_UTF8, UnaCasa::nombre, ByteBufCodecs.VAR_INT, UnaCasa::camas, textos(), UnaCasa::viven, textos(), UnaCasa::trabajan,
                ByteBufCodecs.INT, UnaCasa::aCuanto, UnaCasa::new);
    }

    /** Todas, de la más cercana a la más lejana. */
    public record Casas(List<UnaCasa> todas) implements CustomPacketPayload {
        static final Type<Casas> TIPO = tipo("casas");
        public static final StreamCodec<RegistryFriendlyByteBuf, Casas> CODEC =
                StreamCodec.composite(UnaCasa.CODEC.apply(ByteBufCodecs.list()), Casas::todas, Casas::new);

        @Override
        public Type<Casas> type() {
            return TIPO;
        }
    }

    /**
     * @param archivo cuál se puede abrir en el editor para arreglarlo, o vacío
     * @param donde   como «a 12 bloques», o vacío
     */
    public record Aviso(String texto, String archivo, String donde, boolean grave) {
        static final StreamCodec<RegistryFriendlyByteBuf, Aviso> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Aviso::texto,
                ByteBufCodecs.STRING_UTF8, Aviso::archivo, ByteBufCodecs.STRING_UTF8, Aviso::donde, ByteBufCodecs.BOOL, Aviso::grave, Aviso::new);
    }

    /** Lo que conviene arreglar, primero lo grave. */
    public record Avisos(List<Aviso> todos) implements CustomPacketPayload {
        static final Type<Avisos> TIPO = tipo("avisos");
        public static final StreamCodec<RegistryFriendlyByteBuf, Avisos> CODEC =
                StreamCodec.composite(Aviso.CODEC.apply(ByteBufCodecs.list()), Avisos::todos, Avisos::new);

        @Override
        public Type<Avisos> type() {
            return TIPO;
        }
    }

    /** Un pedazo de calle, en bloques del mundo. El ancho es 0 si no se sabe. */
    public record Tramo(int x1, int z1, int x2, int z2, int ancho) {
        static final StreamCodec<RegistryFriendlyByteBuf, Tramo> CODEC = StreamCodec.composite(ByteBufCodecs.INT, Tramo::x1, ByteBufCodecs.INT, Tramo::z1,
                ByteBufCodecs.INT, Tramo::x2, ByteBufCodecs.INT, Tramo::z2, ByteBufCodecs.VAR_INT, Tramo::ancho, Tramo::new);
    }

    /**
     * Algo con nombre en el mapa. De un vecino o un lugar, las dos esquinas son la misma.
     *
     * @param id el del vecino, para {@link HacerCon}; el de la casa o el del lugar
     */
    public record EnElMapa(String id, String nombre, int x1, int z1, int x2, int z2) {
        static final StreamCodec<RegistryFriendlyByteBuf, EnElMapa> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, EnElMapa::id,
                ByteBufCodecs.STRING_UTF8, EnElMapa::nombre, ByteBufCodecs.INT, EnElMapa::x1, ByteBufCodecs.INT, EnElMapa::z1,
                ByteBufCodecs.INT, EnElMapa::x2, ByteBufCodecs.INT, EnElMapa::z2, EnElMapa::new);
    }

    /** Lo que hay alrededor del jugador. El suelo lo dibuja su propio juego: aquí solo va lo que él no sabe. */
    public record Mapa(List<Tramo> calles, List<EnElMapa> casas, List<EnElMapa> lugares, List<EnElMapa> vecinos) implements CustomPacketPayload {
        static final Type<Mapa> TIPO = tipo("mapa");
        public static final StreamCodec<RegistryFriendlyByteBuf, Mapa> CODEC = StreamCodec.composite(Tramo.CODEC.apply(ByteBufCodecs.list()), Mapa::calles,
                EnElMapa.CODEC.apply(ByteBufCodecs.list()), Mapa::casas, EnElMapa.CODEC.apply(ByteBufCodecs.list()), Mapa::lugares,
                EnElMapa.CODEC.apply(ByteBufCodecs.list()), Mapa::vecinos, Mapa::new);

        @Override
        public Type<Mapa> type() {
            return TIPO;
        }
    }

    /** Algo que ya se hizo, o que no se pudo. */
    public record Noticia(String texto, boolean esError) implements CustomPacketPayload {
        static final Type<Noticia> TIPO = tipo("noticia");
        public static final StreamCodec<RegistryFriendlyByteBuf, Noticia> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Noticia::texto,
                ByteBufCodecs.BOOL, Noticia::esError, Noticia::new);

        @Override
        public Type<Noticia> type() {
            return TIPO;
        }
    }

    /** Quién atiende lo que llega a la computadora del jugador. En el servidor nadie; en el juego lo pone la pantalla del celular. */
    public static Consumer<CustomPacketPayload> alLlegar = mensaje -> { };

    private RedDelCelular() {
    }

    private static StreamCodec<io.netty.buffer.ByteBuf, List<String>> textos() {
        return ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list());
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> tipo(String nombre) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, "celular/" + nombre));
    }

    public static void registrar(RegisterPayloadHandlersEvent evento) {
        evento.registrar(VERSION)
                .playToServer(Pedir.TIPO, Pedir.CODEC, (mensaje, contexto) -> Celular.pedir((ServerPlayer) contexto.player(), mensaje.aplicacion()))
                .playToServer(Foto.TIPO, Foto.CODEC, (mensaje, contexto) -> Celular.foto((ServerPlayer) contexto.player()))
                .playToServer(Elegir.TIPO, Elegir.CODEC, (mensaje, contexto) ->
                        Celular.elegir((ServerPlayer) contexto.player(), mensaje.foto(), mensaje.opcion(), mensaje.dato()))
                .playToServer(Trazar.TIPO, Trazar.CODEC, (mensaje, contexto) ->
                        Celular.trazar((ServerPlayer) contexto.player(), mensaje.paso(), mensaje.dato()))
                .playToServer(HacerCon.TIPO, HacerCon.CODEC, (mensaje, contexto) ->
                        Celular.hacerCon((ServerPlayer) contexto.player(), mensaje.npc(), mensaje.que()))
                .playToServer(PedirBanco.TIPO, PedirBanco.CODEC, (mensaje, contexto) -> Celular.banco((ServerPlayer) contexto.player(), null, 0))
                .playToServer(MandarDinero.TIPO, MandarDinero.CODEC, (mensaje, contexto) ->
                        Celular.banco((ServerPlayer) contexto.player(), mensaje.para(), mensaje.cantidad()))
                .playToClient(Banco.TIPO, Banco.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(Abrir.TIPO, Abrir.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(Visto.TIPO, Visto.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(Trazo.TIPO, Trazo.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(Vecinos.TIPO, Vecinos.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(Rutina.TIPO, Rutina.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(Casas.TIPO, Casas.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(Avisos.TIPO, Avisos.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(Mapa.TIPO, Mapa.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(Noticia.TIPO, Noticia.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje));
    }
}
