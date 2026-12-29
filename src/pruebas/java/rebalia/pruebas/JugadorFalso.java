package rebalia.pruebas;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundChunkBatchFinishedPacket;
import net.minecraft.network.protocol.game.ServerboundChunkBatchReceivedPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import rebalia.mod.RebaliaMod;
import rebalia.mod.celular.RedDelCelular;
import rebalia.mod.charla.Red;
import rebalia.mod.charla.RedDeCartas;
import rebalia.mod.charla.RedDeFrases;
import rebalia.mod.charla.RedDeVecinos;
import rebalia.mod.editor.RedDelEditor;
import rebalia.mod.entidad.NpcEntity;
import rebalia.mod.entidad.RedDePrendas;
import rebalia.mod.llamadas.RedDeLlamadas;
import rebalia.mod.mercado.RedDelMercado;
import rebalia.mod.social.RedDeFotos;
import rebalia.mod.social.RedDeMensajes;
import rebalia.mod.social.RedSocial;

/**
 * Un jugador conectado sin computadora detrás. Para el servidor es como cualquier otro: carga chunks y recibe
 * los avisos de cada criatura, así que sirve para medir. Lo que le mandan se tira.
 */
final class JugadorFalso extends ServerPlayer {
    /** Acepta los mensajes de cualquier mod, como un juego que tiene los mismos mods que el servidor. */
    private static final Set<ResourceLocation> TODOS_LOS_CANALES = new HashSet<>() {
        @Override
        public boolean contains(Object canal) {
            return true;
        }
    };

    /** Lo que el servidor le escribió, en el chat o sobre la barra de objetos. */
    final List<String> mensajes = new ArrayList<>();
    /** Lo que haría un clic en cada mensaje que lo permite. */
    final List<String> clics = new ArrayList<>();
    /** Lo que los NPCs dijeron cerca sin que les hablara. */
    final List<Red.Decir> oidos = new ArrayList<>();
    /** Lo que se ve en su ventana de diálogo, o null si está cerrada. */
    Red.Mostrar ventana;
    /** Lo que se ve en su ventana de compras o del cajero, o null si está cerrada. */
    RedDelMercado.VerTienda tienda;
    RedDelMercado.VerCajero cajero;
    /** Lo último que le enseñó su buzón. */
    RedDeCartas.Mostrar cartas;
    /** Lo que le llegó a su ventana del editor. */
    final List<CustomPacketPayload> delEditor = new ArrayList<>();
    /** Lo que ha visto en videollamadas. */
    int cuadros;
    int poses;
    long bytesDeVideo;
    byte[] ultimoCuadro;
    private final EmbeddedChannel canal;
    private double[][] recorrido;
    private double avance;

    private JugadorFalso(ServerLevel nivel, CommonListenerCookie datos, EmbeddedChannel canal) {
        super(nivel.getServer(), nivel, datos.gameProfile(), datos.clientInformation());
        this.canal = canal;
    }

    static JugadorFalso conectar(ServerLevel nivel, String nombre, double x, double y, double z) {
        UUID uuid = UUID.nameUUIDFromBytes(nombre.getBytes(StandardCharsets.UTF_8));
        var datos = CommonListenerCookie.createInitial(new GameProfile(uuid, nombre), false);
        Connection conexion = new Connection(PacketFlow.SERVERBOUND);
        var canal = new EmbeddedChannel(conexion);
        canal.attr(ChannelAttributes.ADHOC_CHANNELS).set(TODOS_LOS_CANALES);
        var jugador = new JugadorFalso(nivel, datos, canal);
        nivel.getServer().getPlayerList().placeNewPlayer(conexion, jugador, datos);
        // Vuelve como se guardó la última vez, y una prueba pudo dejarlo muerto.
        jugador.setHealth(jugador.getMaxHealth());
        jugador.setGameMode(GameType.CREATIVE);
        jugador.llevar(x, y, z);
        return jugador;
    }

    @Override
    public void sendSystemMessage(Component mensaje, boolean sobreLaBarra) {
        mensajes.add(mensaje.getString());
        mensaje.toFlatList().stream().map(parte -> parte.getStyle().getClickEvent()).filter(Objects::nonNull)
                .map(clic -> clic.getValue()).distinct().forEach(clics::add);
        super.sendSystemMessage(mensaje, sobreLaBarra);
    }

    /** Hace clic derecho en un bloque, con la mano vacía. */
    void tocar(BlockPos bloque) {
        gameMode.useItemOn(this, level(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new BlockHitResult(bloque.getCenter(), Direction.UP, bloque, false));
        leerPaquetes();
    }

    /**
     * Hace clic derecho en un NPC, con las dos manos. Manda el mismo mensaje que el juego, para que también lo revisen
     * los mods que protegen terrenos.
     */
    void hablarCon(NpcEntity npc) {
        tocar(npc, false);
    }

    void tocar(NpcEntity npc, boolean agachado) {
        for (InteractionHand mano : InteractionHand.values()) {
            connection.handleInteract(ServerboundInteractPacket.createInteractionPacket(npc, agachado, mano, Vec3.ZERO));
        }
        leerPaquetes();
    }

    /** Elige esa opción de su ventana, contando desde 0 las que se ven. */
    void elegir(int cual) {
        contestar(ventana.opciones().get(cual).numero());
    }

    /** Manda ese número, esté o no entre lo que ve. */
    void contestar(int numero) {
        RebaliaMod.charlas().contestar(this, ventana.turno(), numero);
        leerPaquetes();
    }

    /** Compra o vende eso, al precio que ve. Devuelve lo que le contestan, o null si le cierran la ventana. */
    String tratar(String clave, int veces) {
        long precio = tienda.ofertas().stream().filter(una -> una.clave().equals(clave)).findFirst().orElseThrow().precio();
        return tratar(clave, veces, precio);
    }

    String tratar(String clave, int veces, long precio) {
        RebaliaMod.mercado().tratar(this, new RedDelMercado.Tratar(clave, veces, precio));
        leerPaquetes();
        return tienda == null ? null : tienda.nota().nota().getString();
    }

    String usarCajero(RedDelMercado.Orden orden, long cantidad, String para) {
        RebaliaMod.mercado().usarCajero(this, new RedDelMercado.UsarCajero(orden.ordinal(), cantidad, para));
        leerPaquetes();
        return cajero == null ? null : cajero.nota().nota().getString();
    }

    /** Lo primero que dice el NPC en su ventana. */
    String leDicen() {
        return ventana == null ? null : ventana.frases().getFirst().texto().getString();
    }

    /** Como su computadora cuando va a dibujar a alguien y le falta esa parte. */
    void pedirDibujo(String parte) {
        RedDePrendas.mandar(this, parte);
        leerPaquetes();
    }

    /** Lo último de esa clase que le llegó al editor, o null. */
    <T> T ultimo(Class<T> clase) {
        leerPaquetes();
        return delEditor.reversed().stream().filter(clase::isInstance).map(clase::cast).findFirst().orElse(null);
    }

    boolean dijeron(String texto) {
        return mensajes.stream().anyMatch(mensaje -> mensaje.contains(texto));
    }

    /** Lo cambia de lugar como si hubiera caminado hasta ahí. */
    void llevar(double x, double y, double z) {
        setPos(x, y, z);
        setOnGround(true);
        serverLevel().getChunkSource().move(this);
    }

    /** Camina en círculos por esas esquinas, a paso de jugador. */
    void recorrer(double[][] esquinas) {
        recorrido = esquinas;
    }

    @Override
    public void tick() {
        super.tick();
        // Lo que Minecraft hace por cada jugador al recibir sus paquetes, sin que la física lo mueva.
        double x = getX();
        double y = getY();
        double z = getZ();
        doTick();
        setDeltaMovement(Vec3.ZERO);
        llevar(x, y, z);
        if (recorrido != null) {
            caminar();
        }
        leerPaquetes();
    }

    /** Lo que le mandaron sin que hiciera nada. */
    void leer() {
        leerPaquetes();
    }

    private void leerPaquetes() {
        connection.getConnection().flushChannel();
        for (Object paquete = canal.readOutbound(); paquete != null; paquete = canal.readOutbound()) {
            if (paquete instanceof ClientboundCustomPayloadPacket propio) {
                if (propio.payload() instanceof Red.Mostrar mostrar) {
                    ventana = mostrar;
                } else if (propio.payload() instanceof Red.Terminar) {
                    ventana = null;
                } else if (propio.payload() instanceof RedDelMercado.VerTienda ver) {
                    tienda = ver;
                } else if (propio.payload() instanceof RedDelMercado.VerCajero ver) {
                    cajero = ver;
                } else if (propio.payload() instanceof RedDelMercado.Cerrar) {
                    tienda = null;
                    cajero = null;
                } else if (propio.payload() instanceof RedDeCartas.Mostrar mostrar) {
                    cartas = mostrar;
                } else if (propio.payload() instanceof RedDeLlamadas.CuadroDe cuadro) {
                    cuadros++;
                    bytesDeVideo += cuadro.jpeg().length;
                    ultimoCuadro = cuadro.jpeg();
                } else if (propio.payload() instanceof RedDeLlamadas.Pose) {
                    poses++;
                } else if (propio.payload() instanceof Red.Decir decir) {
                    oidos.add(decir);
                } else if (propio.payload().getClass().getEnclosingClass() == RedDelEditor.class
                        || propio.payload().getClass().getEnclosingClass() == RedDeFrases.class
                        || propio.payload().getClass().getEnclosingClass() == RedDeVecinos.class
                        || propio.payload().getClass().getEnclosingClass() == RedDelCelular.class
                        || propio.payload().getClass().getEnclosingClass() == RedDeFotos.class
                        || propio.payload().getClass().getEnclosingClass() == RedSocial.class
                        || propio.payload().getClass().getEnclosingClass() == RedDeMensajes.class
                        || propio.payload() instanceof RedDeLlamadas.Estado
                        || propio.payload() instanceof RedDePrendas.Llega) {
                    delEditor.add(propio.payload());
                }
            }
            if (paquete instanceof ClientboundChunkBatchFinishedPacket) {
                // Sin esta respuesta el servidor deja de mandarle chunks y criaturas.
                connection.handleChunkBatchReceived(new ServerboundChunkBatchReceivedPacket(64));
            }
            ReferenceCountUtil.release(paquete);
        }
    }

    private void caminar() {
        avance += 0.216;
        double resto = avance;
        for (int i = 0; ; i = (i + 1) % recorrido.length) {
            double[] a = recorrido[i];
            double[] b = recorrido[(i + 1) % recorrido.length];
            double largo = Math.hypot(b[0] - a[0], b[1] - a[1]);
            if (resto <= largo) {
                llevar(a[0] + (b[0] - a[0]) * resto / largo, getY(), a[1] + (b[1] - a[1]) * resto / largo);
                return;
            }
            resto -= largo;
        }
    }

    void desconectar() {
        connection.onDisconnect(new net.minecraft.network.DisconnectionDetails(Component.literal("Fin de la prueba")));
    }
}
