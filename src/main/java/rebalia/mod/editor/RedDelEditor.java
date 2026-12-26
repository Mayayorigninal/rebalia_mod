package rebalia.mod.editor;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import rebalia.mod.RebaliaMod;
import rebalia.mod.datos.Copias;
import rebalia.mod.datos.Guardador;
import rebalia.mod.datos.Indice;
import rebalia.mod.datos.Problema;

/**
 * Lo que la ventana del editor y el servidor se dicen. Lo que viaja es el archivo completo: la ventana lo cambia y el
 * servidor decide si lo guarda. Así, agregar un campo a los NPCs no cambia nada aquí.
 */
public final class RedDelEditor {
    private static final String VERSION = "4";
    private static final int LARGO_DEL_TEXTO = Guardador.LARGO_MAXIMO;
    /** Un PNG de 64×64 sin comprimir pesa unos 16,500. */
    private static final int PESO_DEL_DIBUJO = 40_000;

    // ---- Del jugador al servidor ----

    /** Quiere ver ese archivo, o la lista de NPCs si está vacío. Con «copia», lo que decía en esa copia. */
    public record Pedir(String archivo, String copia) implements CustomPacketPayload {
        static final Type<Pedir> TIPO = RedDelEditor.tipo("editor/pedir");
        public static final StreamCodec<RegistryFriendlyByteBuf, Pedir> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Pedir::archivo, ByteBufCodecs.STRING_UTF8, Pedir::copia, Pedir::new);

        @Override
        public Type<Pedir> type() {
            return TIPO;
        }
    }

    /** @param texto lo que dirá el archivo, o vacío para borrarlo */
    public record Guardar(String archivo, String huella, Optional<String> texto) implements CustomPacketPayload {
        static final Type<Guardar> TIPO = RedDelEditor.tipo("editor/guardar");
        public static final StreamCodec<RegistryFriendlyByteBuf, Guardar> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Guardar::archivo, ByteBufCodecs.STRING_UTF8, Guardar::huella,
                ByteBufCodecs.stringUtf8(LARGO_DEL_TEXTO).apply(ByteBufCodecs::optional), Guardar::texto, Guardar::new);

        @Override
        public Type<Guardar> type() {
            return TIPO;
        }
    }

    /** Un NPC nuevo donde está parado el jugador. Con «como», igual a ese otro salvo el nombre y el lugar. */
    public record Crear(String nombre, String como) implements CustomPacketPayload {
        static final Type<Crear> TIPO = RedDelEditor.tipo("editor/crear");
        public static final StreamCodec<RegistryFriendlyByteBuf, Crear> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Crear::nombre, ByteBufCodecs.STRING_UTF8, Crear::como, Crear::new);

        @Override
        public Type<Crear> type() {
            return TIPO;
        }
    }

    /** Un punto del mapa con ese nombre donde está parado el jugador. */
    public record MarcarLugar(String nombre) implements CustomPacketPayload {
        static final Type<MarcarLugar> TIPO = RedDelEditor.tipo("editor/marcar");
        public static final StreamCodec<RegistryFriendlyByteBuf, MarcarLugar> CODEC =
                StreamCodec.composite(ByteBufCodecs.STRING_UTF8, MarcarLugar::nombre, MarcarLugar::new);

        @Override
        public Type<MarcarLugar> type() {
            return TIPO;
        }
    }

    /** Una prenda nueva, con su dibujo ya revisado en la computadora de quien la sube. El servidor lo revisa otra vez. */
    public record Subir(String nombre, int tipo, String genero, List<String> etiquetas, byte[] png) implements CustomPacketPayload {
        static final Type<Subir> TIPO = RedDelEditor.tipo("editor/subir");
        public static final StreamCodec<RegistryFriendlyByteBuf, Subir> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Subir::nombre, ByteBufCodecs.VAR_INT, Subir::tipo, ByteBufCodecs.STRING_UTF8, Subir::genero,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(MesaDePrendas.ETIQUETAS)), Subir::etiquetas,
                ByteBufCodecs.byteArray(PESO_DEL_DIBUJO), Subir::png, Subir::new);

        @Override
        public Type<Subir> type() {
            return TIPO;
        }
    }

    /** Muchos NPCs como ese. Con «cuantos» en 0, borrar los que salieron la última vez. */
    public record SacarVarios(String archivo, int cuantos, int ropa, boolean mezclados) implements CustomPacketPayload {
        static final Type<SacarVarios> TIPO = RedDelEditor.tipo("editor/sacar_varios");
        public static final StreamCodec<RegistryFriendlyByteBuf, SacarVarios> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, SacarVarios::archivo, ByteBufCodecs.VAR_INT, SacarVarios::cuantos,
                ByteBufCodecs.VAR_INT, SacarVarios::ropa, ByteBufCodecs.BOOL, SacarVarios::mezclados, SacarVarios::new);

        @Override
        public Type<SacarVarios> type() {
            return TIPO;
        }
    }

    // ---- Del servidor al jugador ----

    /** Su prenda ya está en el servidor, y así se escribe en un NPC. */
    public record Subida(String prenda, int tipo) implements CustomPacketPayload {
        static final Type<Subida> TIPO = RedDelEditor.tipo("editor/subida");
        public static final StreamCodec<RegistryFriendlyByteBuf, Subida> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Subida::prenda, ByteBufCodecs.VAR_INT, Subida::tipo, Subida::new);

        @Override
        public Type<Subida> type() {
            return TIPO;
        }
    }

    /** Los NPCs que salieron de una plantilla, y a cuántos no les tocó una cama libre. */
    public record Sacados(List<String> nombres, int sinCama) implements CustomPacketPayload {
        static final Type<Sacados> TIPO = RedDelEditor.tipo("editor/sacados");
        public static final StreamCodec<RegistryFriendlyByteBuf, Sacados> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Sacados::nombres, ByteBufCodecs.VAR_INT, Sacados::sinCama, Sacados::new);

        @Override
        public Type<Sacados> type() {
            return TIPO;
        }
    }

    /** Lo que hay para escoger. Con «abrir», también se abre la ventana con la lista de NPCs. */
    public record Catalogo(Indice indice, boolean abrir) implements CustomPacketPayload {
        static final Type<Catalogo> TIPO = RedDelEditor.tipo("editor/catalogo");
        public static final StreamCodec<RegistryFriendlyByteBuf, Catalogo> CODEC = StreamCodec.of((salida, uno) -> {
            IndiceEnRed.escribir(salida, uno.indice);
            salida.writeBoolean(uno.abrir);
        }, entrada -> new Catalogo(IndiceEnRed.leer(entrada), entrada.readBoolean()));

        @Override
        public Type<Catalogo> type() {
            return TIPO;
        }
    }

    /**
     * Un archivo para editar.
     *
     * @param huella   la de lo que dice ahora en el servidor
     * @param deCopia  si el texto es de una copia y no de lo que está en uso
     */
    public record Archivo(String archivo, String huella, String texto, boolean deCopia, List<Copias.Copia> copias)
            implements CustomPacketPayload {
        static final Type<Archivo> TIPO = RedDelEditor.tipo("editor/archivo");
        public static final StreamCodec<RegistryFriendlyByteBuf, Archivo> CODEC = StreamCodec.of((salida, uno) -> {
            salida.writeUtf(uno.archivo);
            salida.writeUtf(uno.huella);
            salida.writeUtf(uno.texto, LARGO_DEL_TEXTO);
            salida.writeBoolean(uno.deCopia);
            salida.writeCollection(uno.copias, (buf, copia) -> {
                buf.writeUtf(copia.nombre());
                buf.writeUtf(copia.cuando());
                buf.writeUtf(copia.quien());
            });
        }, entrada -> new Archivo(entrada.readUtf(), entrada.readUtf(), entrada.readUtf(LARGO_DEL_TEXTO), entrada.readBoolean(),
                entrada.readList(buf -> new Copias.Copia(buf.readUtf(), buf.readUtf(), buf.readUtf()))));

        @Override
        public Type<Archivo> type() {
            return TIPO;
        }
    }

    /**
     * Qué pasó al guardar.
     *
     * @param fin       el lugar de su {@link rebalia.mod.datos.Guardador.Fin}
     * @param huella    la de lo que quedó guardado
     * @param problemas lo que está mal, o los avisos si sí se guardó
     */
    public record Respuesta(String archivo, int fin, String huella, List<Problema> problemas) implements CustomPacketPayload {
        static final Type<Respuesta> TIPO = RedDelEditor.tipo("editor/respuesta");
        public static final StreamCodec<RegistryFriendlyByteBuf, Respuesta> CODEC = StreamCodec.of((salida, uno) -> {
            salida.writeUtf(uno.archivo);
            salida.writeVarInt(uno.fin);
            salida.writeUtf(uno.huella);
            salida.writeCollection(uno.problemas, (buf, problema) -> {
                buf.writeUtf(problema.archivo());
                buf.writeVarInt(problema.linea());
                buf.writeUtf(problema.mensaje());
                buf.writeBoolean(problema.grave());
            });
        }, entrada -> new Respuesta(entrada.readUtf(), entrada.readVarInt(), entrada.readUtf(),
                entrada.readList(buf -> new Problema(buf.readUtf(), buf.readVarInt(), buf.readUtf(), buf.readBoolean()))));

        @Override
        public Type<Respuesta> type() {
            return TIPO;
        }
    }

    /** Algo que no se pudo hacer, o que ya se hizo. */
    public record Noticia(String texto, boolean esError) implements CustomPacketPayload {
        static final Type<Noticia> TIPO = RedDelEditor.tipo("editor/noticia");
        public static final StreamCodec<RegistryFriendlyByteBuf, Noticia> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Noticia::texto, ByteBufCodecs.BOOL, Noticia::esError, Noticia::new);

        @Override
        public Type<Noticia> type() {
            return TIPO;
        }
    }

    /** Quién atiende lo que llega a la computadora del jugador. En el servidor nadie; en el juego lo pone el editor. */
    public static Consumer<CustomPacketPayload> alLlegar = mensaje -> { };

    private RedDelEditor() {
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> tipo(String nombre) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(RebaliaMod.ID, nombre));
    }

    public static void registrar(RegisterPayloadHandlersEvent evento) {
        evento.registrar(VERSION)
                .playToServer(Pedir.TIPO, Pedir.CODEC, (mensaje, contexto) -> Mesa.pedir((ServerPlayer) contexto.player(), mensaje))
                .playToServer(Guardar.TIPO, Guardar.CODEC, (mensaje, contexto) -> Mesa.guardar((ServerPlayer) contexto.player(), mensaje))
                .playToServer(Crear.TIPO, Crear.CODEC, (mensaje, contexto) -> Mesa.crear((ServerPlayer) contexto.player(), mensaje))
                .playToServer(MarcarLugar.TIPO, MarcarLugar.CODEC, (mensaje, contexto) ->
                        Mesa.marcar((ServerPlayer) contexto.player(), mensaje.nombre()))
                .playToServer(Subir.TIPO, Subir.CODEC, (mensaje, contexto) -> MesaDePrendas.subir((ServerPlayer) contexto.player(), mensaje))
                .playToServer(SacarVarios.TIPO, SacarVarios.CODEC, (mensaje, contexto) ->
                        MesaDePlantillas.sacar((ServerPlayer) contexto.player(), mensaje))
                .playToClient(Subida.TIPO, Subida.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(Sacados.TIPO, Sacados.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(Catalogo.TIPO, Catalogo.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(Archivo.TIPO, Archivo.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(Respuesta.TIPO, Respuesta.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(Noticia.TIPO, Noticia.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje));
    }
}
