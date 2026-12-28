package rebalia.mod.charla;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;
import rebalia.mod.RebaliaMod;
import rebalia.mod.Registros;
import rebalia.mod.datos.Ficha;
import rebalia.mod.datos.Hora;
import rebalia.mod.dialogo.Carta;
import rebalia.mod.dialogo.Cartas;
import rebalia.mod.dialogo.Instante;
import rebalia.mod.dialogo.Textos;
import rebalia.mod.poblacion.Vecino;

/** Manda, avisa y enseña las cartas. Lo que llega del jugador se vuelve a comprobar aquí. */
public final class Cartero {
    private static final Logger REGISTRO = LogUtils.getLogger();
    /** Cada cuántos ticks se revisa si llegó algo. */
    private static final int REVISAR_CADA = 40;

    private Cartero() {
    }

    private static Cartas suyas(ServerPlayer jugador) {
        return jugador.getData(Registros.CARTAS);
    }

    private static Carta carta(Cartas.Sobre sobre) {
        return RebaliaMod.poblacion().datos().cartas().get(sobre.carta());
    }

    private static ContextoDelJuego contexto(ServerPlayer jugador, Cartas.Sobre sobre) {
        return new ContextoDelJuego(jugador, sobre.npc(), "carta " + sobre.carta());
    }

    private static String de(ServerPlayer jugador, Carta carta, Cartas.Sobre sobre) {
        return carta.de() != null ? carta.de() : contexto(jugador, sobre).nombreDelNpc();
    }

    // ---- Mandar y avisar ----

    /**
     * @param npc quién la manda, o "" si es un comando
     * @return por qué no se mandó, o null
     */
    public static String enviar(ServerPlayer jugador, String carta, String npc, int dias) {
        if (!RebaliaMod.poblacion().datos().cartas().containsKey(carta)) {
            return "No existe la carta «" + carta + "». Se escriben en cartas/";
        }
        return suyas(jugador).enviar(carta, npc, dias, MemoriaGuardada.ahora(jugador.server)) ? null
                : "Ya tiene esa carta y no la ha leído";
    }

    public static void tick(MinecraftServer servidor) {
        if (servidor.getTickCount() % REVISAR_CADA != 0) {
            return;
        }
        Instante ahora = MemoriaGuardada.ahora(servidor);
        for (ServerPlayer jugador : servidor.getPlayerList().getPlayers()) {
            // Casi nadie tiene cartas, y preguntar no debe crearle una lista vacía.
            if (!jugador.hasData(Registros.CARTAS)) {
                continue;
            }
            for (Cartas.Sobre sobre : suyas(jugador).llegaron(ahora)) {
                if (!sobre.avisada() && carta(sobre) != null) {
                    suyas(jugador).yaSeAviso(sobre);
                    avisar(jugador, "Te llegó una carta de " + de(jugador, carta(sobre), sobre) + ". ");
                }
            }
        }
    }

    /** Al entrar se le recuerdan las que dejó sin leer. De las recién llegadas avisa {@link #tick}. */
    public static void alEntrar(ServerPlayer jugador) {
        if (RebaliaMod.poblacion() == null || !jugador.hasData(Registros.CARTAS)) {
            return;
        }
        long sinLeer = suyas(jugador).llegaron(MemoriaGuardada.ahora(jugador.server)).stream()
                .filter(una -> una.avisada() && !una.leida() && carta(una) != null).count();
        if (sinLeer > 0) {
            avisar(jugador, sinLeer == 1 ? "Tienes una carta sin leer. " : "Tienes " + sinLeer + " cartas sin leer. ");
        }
    }

    private static void avisar(ServerPlayer jugador, String texto) {
        jugador.sendSystemMessage(Component.literal(texto).withStyle(ChatFormatting.GOLD)
                .append(Component.literal("[Leer]").withStyle(estilo -> estilo.withColor(ChatFormatting.YELLOW).withUnderlined(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/rebalia cartas")))));
    }

    // ---- Leer ----

    public static void abrir(ServerPlayer jugador) {
        mostrar(jugador, true, "");
    }

    public static void tocar(ServerPlayer jugador, int numero, boolean tirar) {
        Cartas.Sobre sobre = RebaliaMod.poblacion() == null || !jugador.hasData(Registros.CARTAS) ? null
                : suyas(jugador).buscar(numero, MemoriaGuardada.ahora(jugador.server));
        Carta carta = sobre == null ? null : carta(sobre);
        String nota = "";
        if (carta != null && tirar) {
            // Sin abrir podría traer algo, y se perdería por un clic.
            nota = sobre.leida() ? "" : "Ábrela antes de tirarla";
            if (sobre.leida()) {
                suyas(jugador).tirar(sobre);
            }
        } else if (carta != null && !sobre.leida()) {
            var contexto = contexto(jugador, sobre);
            String motivo = jugador.isAlive() && !jugador.isSpectator() ? carta.recibir(contexto) : "Ahora no la puedes abrir";
            nota = motivo == null ? "" : motivo;
            if (motivo == null) {
                suyas(jugador).yaSeLeyo(sobre);
                Vecino vecino = RebaliaMod.poblacion().vecino(sobre.npc());
                if (vecino != null) {
                    Recordador.ocurrio(jugador, vecino, contexto.loOcurrido());
                }
                REGISTRO.info("{} abrió la carta «{}»", jugador.getGameProfile().getName(), carta.id());
            }
        }
        mostrar(jugador, false, nota);
    }

    private static void mostrar(ServerPlayer jugador, boolean abre, String nota) {
        Instante ahora = MemoriaGuardada.ahora(jugador.server);
        List<RedDeCartas.Vista> vistas = new ArrayList<>();
        for (Cartas.Sobre sobre : suyas(jugador).llegaron(ahora)) {
            Carta carta = carta(sobre);
            if (carta != null) {
                var contexto = contexto(jugador, sobre);
                long hace = Math.floorDiv(ahora.hora(), Hora.DIA) - Math.floorDiv(sobre.enviada().hora(), Hora.DIA) - sobre.dias();
                vistas.add(new RedDeCartas.Vista(sobre.numero(), de(jugador, carta, sobre), Formato.leer(Textos.llenar(carta.asunto(), contexto)),
                        (int) Math.clamp(hace, 0, Integer.MAX_VALUE),
                        sobre.leida() ? Optional.of(Formato.leer(Textos.llenar(carta.texto(), contexto))) : Optional.empty()));
            }
        }
        PacketDistributor.sendToPlayer(jugador, new RedDeCartas.Mostrar(vistas, abre, nota));
    }

    /** Cómo se llama ese NPC, o «Alguien» si ya no existe. */
    static String nombre(String npc) {
        Ficha ficha = RebaliaMod.poblacion().datos().fichas().get(npc);
        return ficha == null ? "Alguien" : ficha.nombre();
    }
}
