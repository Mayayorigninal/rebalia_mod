package rebalia.mod.llamadas;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.StringUtil;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;
import rebalia.mod.Ajustes;
import rebalia.mod.celular.Celular;
import rebalia.mod.social.Fotograma;

/** Une la {@link Centralita} con el juego: quién puede contestar, a quién le llega el video y con quién va la voz. */
public final class Telefonista {
    /**
     * Dónde se anota en cada jugador con quién habla: el número de su llamada, o nada si no está en una o apagó su micrófono.
     * Lo lee «rebalia_voz», un mod aparte que habla con Simple Voice Chat y no usa código de este.
     */
    public static final String VOZ = "rebalia_mod_llamada";
    private static final String OYE = "rebalia_mod_oye";
    private static final String MOD_DE_VOZ = "rebalia_voz";
    private static final int POSE_CADA = 2;
    private static final int REVISAR_CADA = 10;
    private static final int KB = 1000;

    private static MinecraftServer servidor;
    private static Centralita centralita = new Centralita(Telefonista::avisar);
    private static final Map<UUID, Long> ULTIMO_CUADRO = new HashMap<>();
    /** Cuándo podrá volver a marcar cada quien. */
    private static final Map<UUID, Long> PUEDE_MARCAR = new HashMap<>();

    private Telefonista() {
    }

    private static ServerPlayer jugador(UUID quien) {
        return servidor == null ? null : servidor.getPlayerList().getPlayer(quien);
    }

    private static void avisar(UUID para, Llamada llamada, Fase fase, String dicho) {
        ServerPlayer jugador = jugador(para);
        if (jugador == null) {
            return;
        }
        anotarVoz(jugador, llamada, fase);
        List<RedDeLlamadas.Persona> personas = llamada.desde(para).stream().map(una -> new RedDeLlamadas.Persona(una.quien(), una.nombre(), una.entro(),
                una.microfono(), una.video().ordinal(), una.filtro())).toList();
        mandar(jugador, new RedDeLlamadas.Estado(llamada.id(), fase.ordinal(), personas, llamada.segundos(System.currentTimeMillis()), limites(), dicho));
    }

    private static void anotarVoz(ServerPlayer jugador, Llamada llamada, Fase fase) {
        boolean habla = fase == Fase.EN_LLAMADA;
        jugador.getPersistentData().putInt(OYE, habla ? llamada.id() : 0);
        jugador.getPersistentData().putInt(VOZ, habla && llamada.una(jugador.getUUID()).microfono() ? llamada.id() : 0);
    }

    private static RedDeLlamadas.Limites limites() {
        return new RedDeLlamadas.Limites(ModList.get().isLoaded(MOD_DE_VOZ), Ajustes.PESO_DEL_CUADRO.get() * KB, Ajustes.CUADROS_POR_SEGUNDO.get());
    }

    private static void mandar(ServerPlayer jugador, CustomPacketPayload mensaje) {
        if (!jugador.hasDisconnected()) {
            PacketDistributor.sendToPlayer(jugador, mensaje);
        }
    }

    // ---- Lo que pide el jugador ----

    public static void marcar(ServerPlayer jugador, UUID a) {
        servidor = jugador.server;
        long ahora = System.currentTimeMillis();
        if (PUEDE_MARCAR.getOrDefault(jugador.getUUID(), 0L) > ahora) {
            return;
        }
        PUEDE_MARCAR.put(jugador.getUUID(), ahora + KB);
        ServerPlayer otro = jugador(a);
        String motivo = !Celular.lleva(jugador) ? Celular.SIN_CELULAR : otro == null ? "No está conectado"
                : !Celular.lleva(otro) ? otro.getGameProfile().getName() + " no lleva su celular"
                : centralita.marcar(jugador.getUUID(), jugador.getGameProfile().getName(), a, otro.getGameProfile().getName(),
                        Ajustes.PERSONAS_POR_LLAMADA.get(), ahora);
        if (motivo == null) {
            return;
        }
        // Si ya estaba en una, sigue en ella y solo se le explica.
        Llamada suya = centralita.de(jugador.getUUID());
        avisar(jugador.getUUID(), suya == null ? new Llamada(0) : suya, suya == null ? Fase.TERMINO : suya.fase(jugador.getUUID()), motivo);
    }

    public static void contestar(ServerPlayer jugador, int llamada, boolean si) {
        if (!si || Celular.lleva(jugador)) {
            centralita.contestar(jugador.getUUID(), llamada, si, System.currentTimeMillis());
        }
    }

    public static void poner(ServerPlayer jugador, RedDeLlamadas.Poner pedido) {
        Video[] videos = Video.values();
        if (pedido.video() >= 0 && pedido.video() < videos.length) {
            centralita.poner(jugador.getUUID(), pedido.microfono(), videos[pedido.video()], StringUtil.filterText(pedido.filtro()),
                    Ajustes.LLAMADAS_CON_VIDEO.get());
        }
    }

    /** Pasa a los otros sin guardarse. Los que van muy seguido, pesan de más o no son una imagen se tiran. */
    public static void cuadro(ServerPlayer jugador, byte[] jpeg) {
        List<Llamada.Persona> otros = centralita.companeros(jugador.getUUID());
        if (otros.isEmpty() || centralita.de(jugador.getUUID()).una(jugador.getUUID()).video() != Video.REAL
                || jpeg.length == 0 || jpeg.length > Ajustes.PESO_DEL_CUADRO.get() * KB) {
            return;
        }
        long ahora = System.currentTimeMillis();
        long pausa = KB / Ajustes.CUADROS_POR_SEGUNDO.get();
        long antes = ULTIMO_CUADRO.getOrDefault(jugador.getUUID(), 0L);
        // Con algo de margen: los cuadros nunca llegan parejos.
        if (ahora - antes < pausa * 3 / 4) {
            return;
        }
        ULTIMO_CUADRO.put(jugador.getUUID(), Math.max(antes + pausa * 3 / 4, ahora - pausa / 4));
        RedDeLlamadas.CuadroDe cuadro;
        try {
            cuadro = new RedDeLlamadas.CuadroDe(jugador.getUUID(), Fotograma.leer(jpeg).jpeg());
        } catch (IllegalArgumentException mala) {
            return;
        }
        otros.stream().map(una -> jugador(una.quien())).filter(otro -> otro != null).forEach(otro -> mandar(otro, cuadro));
    }

    // ---- Lo que pasa solo ----

    public static void tick(MinecraftServer actual) {
        servidor = actual;
        centralita.tick(System.currentTimeMillis());
        for (Llamada llamada : centralita.todas()) {
            for (Llamada.Persona persona : llamada.desde(null)) {
                ServerPlayer jugador = jugador(persona.quien());
                if (jugador == null) {
                    centralita.sacar(persona.quien(), persona.nombre() + " se fue");
                } else if (!jugador.isAlive() || servidor.getTickCount() % REVISAR_CADA == 0 && !Celular.lleva(jugador)) {
                    centralita.sacar(persona.quien(), persona.nombre() + (jugador.isAlive() ? " ya no lleva su celular" : " murió"));
                } else if (persona.video() == Video.LIGERO && servidor.getTickCount() % POSE_CADA == 0) {
                    posar(jugador);
                }
            }
        }
    }

    private static void posar(ServerPlayer jugador) {
        var pose = new RedDeLlamadas.Pose(jugador.getUUID(), Mth.wrapDegrees(jugador.yHeadRot - jugador.yBodyRot), jugador.getXRot(),
                jugador.getAttackAnim(1), jugador.isCrouching(), !jugador.onGround());
        for (Llamada.Persona otro : centralita.companeros(jugador.getUUID())) {
            ServerPlayer quien = jugador(otro.quien());
            if (quien != null) {
                mandar(quien, pose);
            }
        }
    }

    /** Si el servidor se cayó a media llamada, su archivo todavía lo dice. */
    public static void alEntrar(ServerPlayer jugador) {
        jugador.getPersistentData().remove(VOZ);
        jugador.getPersistentData().remove(OYE);
    }

    public static void olvidar(ServerPlayer jugador) {
        centralita.sacar(jugador.getUUID(), jugador.getGameProfile().getName() + " se fue");
        ULTIMO_CUADRO.remove(jugador.getUUID());
        PUEDE_MARCAR.remove(jugador.getUUID());
    }

    public static void olvidarTodo() {
        centralita = new Centralita(Telefonista::avisar);
        ULTIMO_CUADRO.clear();
        PUEDE_MARCAR.clear();
        servidor = null;
    }
}
