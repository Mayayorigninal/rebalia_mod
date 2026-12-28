package rebalia.mod.charla;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import rebalia.mod.dialogo.Conversacion;
import rebalia.mod.dialogo.Menu;

/** Escribe la charla en el chat, solo para ese jugador. Las opciones se eligen con un clic. */
final class EnElChat implements Pantalla {
    /** Lo que se espera después de cada frase, para que dé tiempo de leerla. */
    private static final int PAUSA_MINIMA = 20;
    private static final int PAUSA_MAXIMA = 80;

    private record Renglon(Component texto, int pausa) {
    }

    private final Charla charla;
    private final Deque<Renglon> pendientes = new ArrayDeque<>();
    private int espera;
    private boolean esperaRespuesta;

    EnElChat(Charla charla) {
        this.charla = charla;
    }

    @Override
    public void mostrar(Conversacion.Turno turno) {
        for (int i = 0; i < turno.dichos().size(); i++) {
            Conversacion.Dicho dicho = turno.dichos().get(i);
            boolean ultimo = i == turno.dichos().size() - 1;
            pendientes.add(new Renglon(Component.literal(charla.nombre(dicho) + ": ").withStyle(ChatFormatting.GOLD)
                    .append(Formato.leer(dicho.partes(), charla.jugador.registryAccess()).withStyle(ChatFormatting.WHITE)),
                    ultimo ? 10 : Math.clamp(dicho.texto().length(), PAUSA_MINIMA, PAUSA_MAXIMA)));
        }
        int numero = 1;
        for (Conversacion.Respuesta respuesta : turno.respuestas()) {
            pendientes.add(new Renglon(opcion(turno.numero(), numero++, respuesta), 0));
        }
        if (!turno.acciones().isEmpty()) {
            pendientes.add(new Renglon(acciones(turno), 0));
        }
        esperaRespuesta = !turno.respuestas().isEmpty();
    }

    @Override
    public void ocurrio(List<Component> que) {
        que.forEach(uno -> pendientes.add(new Renglon(Component.literal("✦ ").append(uno).withStyle(ChatFormatting.GRAY), 0)));
    }

    /** Todas en un renglón, para no llenar el chat. */
    private static Component acciones(Conversacion.Turno turno) {
        MutableComponent todas = Component.literal("  También puedes: ").withStyle(ChatFormatting.GRAY);
        String separador = "";
        for (Menu.Accion una : turno.acciones()) {
            if (una.motivo() == null) {
                todas.append(separador).append(alElegir(Component.literal(una.nombre()), turno.numero(), una.numero()));
                separador = " · ";
            }
        }
        return todas;
    }

    private static MutableComponent alElegir(MutableComponent texto, int turno, int numero) {
        return texto.withStyle(estilo -> estilo.withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/rebalia responder " + turno + " " + numero))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Clic para elegirla"))));
    }

    private Component opcion(int turno, int numero, Conversacion.Respuesta respuesta) {
        MutableComponent texto = Component.literal("  [" + numero + "] ")
                .append(respuesta.texto().isEmpty() ? Component.literal("Seguir") : Formato.leer(respuesta.texto()));
        Component motivo = charla.motivo(respuesta);
        if (motivo != null) {
            return texto.append(Component.literal(" (").append(motivo).append(")")).withStyle(ChatFormatting.DARK_GRAY);
        }
        return alElegir(texto, turno, respuesta.opcion());
    }

    @Override
    public void eligio(String texto) {
        if (!texto.isEmpty()) {
            charla.jugador.sendSystemMessage(Component.literal(charla.jugador.getGameProfile().getName() + ": ")
                    .withStyle(ChatFormatting.GRAY).append(Formato.leer(texto)));
        }
    }

    @Override
    public boolean tick() {
        if (espera > 0) {
            espera--;
        }
        while (espera == 0 && !pendientes.isEmpty()) {
            Renglon renglon = pendientes.remove();
            charla.jugador.sendSystemMessage(renglon.texto());
            espera = renglon.pausa();
        }
        return pendientes.isEmpty() && espera == 0 && !esperaRespuesta;
    }

    @Override
    public boolean apurar() {
        if (pendientes.isEmpty()) {
            return false;
        }
        pendientes.forEach(renglon -> charla.jugador.sendSystemMessage(renglon.texto()));
        pendientes.clear();
        espera = 0;
        return true;
    }

    @Override
    public void terminar(ServerPlayer jugador) {
        // Lo que quedaba por decir se pierde: el jugador se alejó.
    }
}
