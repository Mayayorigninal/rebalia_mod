package rebalia.mod.editor;

import java.util.ArrayList;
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
import rebalia.mod.datos.Punto;
import rebalia.mod.entidad.AparienciaEnRed;

/**
 * Lo que la ventana del editor y el servidor se dicen. Lo que viaja es el archivo completo: la ventana lo cambia y el
 * servidor decide si lo guarda. Así, agregar un campo a los NPCs no cambia nada aquí.
 */
public final class RedDelEditor {
    private static final String VERSION = "2";
    private static final int LARGO_DEL_TEXTO = Guardador.LARGO_MAXIMO;
    private static final int CUANTOS = 20_000;

    // ---- Del jugador al servidor ----

    /** Quiere ver ese archivo, o la lista de NPCs si está vacío. Con «copia», lo que decía en esa copia. */
    public record Pedir(String archivo, String copia) implements CustomPacketPayload {
        static final Type<Pedir> TIPO = tipo("editor/pedir");
        public static final StreamCodec<RegistryFriendlyByteBuf, Pedir> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Pedir::archivo, ByteBufCodecs.STRING_UTF8, Pedir::copia, Pedir::new);

        @Override
        public Type<Pedir> type() {
            return TIPO;
        }
    }

    /** @param texto lo que dirá el archivo, o vacío para borrarlo */
    public record Guardar(String archivo, String huella, Optional<String> texto) implements CustomPacketPayload {
        static final Type<Guardar> TIPO = tipo("editor/guardar");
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
        static final Type<Crear> TIPO = tipo("editor/crear");
        public static final StreamCodec<RegistryFriendlyByteBuf, Crear> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Crear::nombre, ByteBufCodecs.STRING_UTF8, Crear::como, Crear::new);

        @Override
        public Type<Crear> type() {
            return TIPO;
        }
    }

    /** Un punto del mapa con ese nombre donde está parado el jugador. */
    public record MarcarLugar(String nombre) implements CustomPacketPayload {
        static final Type<MarcarLugar> TIPO = tipo("editor/marcar");
        public static final StreamCodec<RegistryFriendlyByteBuf, MarcarLugar> CODEC =
                StreamCodec.composite(ByteBufCodecs.STRING_UTF8, MarcarLugar::nombre, MarcarLugar::new);

        @Override
        public Type<MarcarLugar> type() {
            return TIPO;
        }
    }

    // ---- Del servidor al jugador ----

    /** Lo que hay para escoger. Con «abrir», también se abre la ventana con la lista de NPCs. */
    public record Catalogo(Indice indice, boolean abrir) implements CustomPacketPayload {
        static final Type<Catalogo> TIPO = tipo("editor/catalogo");
        public static final StreamCodec<RegistryFriendlyByteBuf, Catalogo> CODEC = StreamCodec.of((salida, uno) -> {
            escribirIndice(salida, uno.indice);
            salida.writeBoolean(uno.abrir);
        }, entrada -> new Catalogo(leerIndice(entrada), entrada.readBoolean()));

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
        static final Type<Archivo> TIPO = tipo("editor/archivo");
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
        static final Type<Respuesta> TIPO = tipo("editor/respuesta");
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
        static final Type<Noticia> TIPO = tipo("editor/noticia");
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
                .playToClient(Catalogo.TIPO, Catalogo.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(Archivo.TIPO, Archivo.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(Respuesta.TIPO, Respuesta.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje))
                .playToClient(Noticia.TIPO, Noticia.CODEC, (mensaje, contexto) -> alLlegar.accept(mensaje));
    }

    private static void escribirIndice(RegistryFriendlyByteBuf salida, Indice indice) {
        salida.writeCollection(indice.npcs(), (buf, npc) -> {
            buf.writeUtf(npc.id());
            buf.writeUtf(npc.archivo());
            buf.writeUtf(npc.nombre());
            buf.writeUtf(npc.titulo());
            buf.writeBoolean(npc.apariencia() != null);
            if (npc.apariencia() != null) {
                AparienciaEnRed.CODEC.encode(salida, npc.apariencia());
            }
        });
        for (List<Indice.Suelto> grupo : List.of(indice.agendas(), indice.dias(), indice.dialogos(), indice.repertorios())) {
            salida.writeCollection(grupo, (buf, suelto) -> {
                buf.writeUtf(suelto.id());
                buf.writeUtf(suelto.archivo());
                buf.writeVarInt(suelto.usos());
                buf.writeCollection(suelto.apodos(), (otro, apodo) -> otro.writeUtf(apodo));
            });
        }
        salida.writeCollection(indice.puntos(), (buf, punto) -> {
            buf.writeUtf(punto.nombre());
            buf.writeUtf(punto.mundo());
            buf.writeDouble(punto.x());
            buf.writeDouble(punto.y());
            buf.writeDouble(punto.z());
        });
    }

    private static Indice leerIndice(RegistryFriendlyByteBuf entrada) {
        List<Indice.Persona> npcs = new ArrayList<>();
        for (int quedan = cuantos(entrada); quedan > 0; quedan--) {
            npcs.add(new Indice.Persona(entrada.readUtf(), entrada.readUtf(), entrada.readUtf(), entrada.readUtf(),
                    entrada.readBoolean() ? AparienciaEnRed.CODEC.decode(entrada) : null));
        }
        List<List<Indice.Suelto>> grupos = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            grupos.add(entrada.readList(buf -> new Indice.Suelto(buf.readUtf(), buf.readUtf(), buf.readVarInt(),
                    buf.readList(otro -> otro.readUtf()))));
        }
        return new Indice(npcs, grupos.get(0), grupos.get(1), grupos.get(2), grupos.get(3), entrada.readList(buf -> new Punto(buf.readUtf(),
                buf.readUtf(), buf.readDouble(), buf.readDouble(), buf.readDouble(), Float.NaN, 0, false)));
    }

    private static int cuantos(RegistryFriendlyByteBuf entrada) {
        return Math.min(entrada.readVarInt(), CUANTOS);
    }
}
