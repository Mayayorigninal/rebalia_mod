package rebalia.mod.charla;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import rebalia.mod.Ajustes;
import rebalia.mod.dialogo.Conversacion;
import rebalia.mod.dialogo.Dialogo;
import rebalia.mod.poblacion.Vecino;

/** Un jugador hablando con un NPC. */
final class Charla {
    final ServerPlayer jugador;
    final Vecino vecino;
    final Conversacion conversacion;
    final Pantalla pantalla;
    /** Empezó con un comando: no importa a qué distancia estén. */
    private final boolean deLejos;
    /** Los NPCs que dijeron algo. Se quedan escuchando mientras dure la charla. */
    private final List<Vecino> presentes = new ArrayList<>();
    private int sinContestar;

    Charla(ServerPlayer jugador, Vecino vecino, boolean deLejos) {
        Dialogo dialogo = vecino.ficha().dialogo();
        this.jugador = jugador;
        this.vecino = vecino;
        this.deLejos = deLejos;
        this.conversacion = new Conversacion(dialogo, new ContextoDelJuego(jugador, vecino));
        this.pantalla = dialogo.enChat() ? new EnElChat(this) : new EnVentana(this);
        presentes.add(vecino);
    }

    void mostrar(Conversacion.Turno turno) {
        sinContestar = 0;
        for (Conversacion.Dicho dicho : turno.dichos()) {
            Vecino quien = quienDice(dicho);
            if (quien != null && !presentes.contains(quien)) {
                presentes.add(quien);
            }
        }
        pantalla.mostrar(turno);
    }

    /** Null si no lo dice un NPC, o si ese NPC no existe. */
    Vecino quienDice(Conversacion.Dicho dicho) {
        return dicho.como() != null ? null
                : dicho.quien() == null ? vecino : vecino.poblacion().vecino(dicho.quien());
    }

    String nombre(Conversacion.Dicho dicho) {
        Vecino quien = quienDice(dicho);
        return quien != null ? quien.ficha().nombre() : dicho.como() != null ? dicho.como() : dicho.quien();
    }

    /** Por qué no puede elegirla, o null si puede. */
    Component motivo(Conversacion.Respuesta respuesta) {
        if (respuesta.motivo() != null) {
            return Formato.leer(respuesta.motivo());
        }
        return respuesta.falta() == null ? null : Component.literal("Necesitas " + respuesta.falta().cantidad() + " × ")
                .append(Objetos.nombre(respuesta.falta().objeto(), jugador.registryAccess()));
    }

    /** Una vez por tick. Devuelve false cuando se debe terminar. */
    boolean sigue() {
        if (!jugador.isAlive() || jugador.hasDisconnected() || jugador.isSpectator()
                || ++sinContestar > Ajustes.ESPERA_DE_RESPUESTA.get() * 20 || pantalla.tick()) {
            return false;
        }
        if (deLejos) {
            return true;
        }
        if (!estanCerca(vecino)) {
            return false;
        }
        presentes.stream().filter(this::estanCerca).forEach(uno -> uno.atender(jugador));
        return true;
    }

    boolean estanCerca(Vecino uno) {
        double distancia = Ajustes.DISTANCIA_PARA_HABLAR.get();
        return uno.cuerpo() != null && uno.cuerpo().isAlive() && uno.cuerpo().level() == jugador.level()
                && uno.cuerpo().distanceToSqr(jugador) <= distancia * distancia;
    }
}
