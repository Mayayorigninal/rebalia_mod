package rebalia.mod.charla;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;
import rebalia.mod.dialogo.Conversacion;
import rebalia.mod.dialogo.Dialogo;
import rebalia.mod.dialogo.Parte;
import rebalia.mod.dialogo.Trozo;
import rebalia.mod.entidad.Animo;
import rebalia.mod.mercado.Dinero;
import rebalia.mod.poblacion.Vecino;

/** Un jugador hablando con un NPC. */
public final class Charla {
    final ServerPlayer jugador;
    final Vecino vecino;
    final ContextoDelJuego contexto;
    final Conversacion conversacion;
    final Pantalla pantalla;
    /** Empezó con un comando: no importa a qué distancia estén. */
    private final boolean deLejos;
    /** Los NPCs que dijeron algo. Se quedan escuchando mientras dure la charla. */
    private final List<Vecino> presentes = new ArrayList<>();
    /** Lo que pasó y todavía no ve. */
    final List<Parte> porEnsenar = new ArrayList<>();
    private int sinContestar;

    Charla(ServerPlayer jugador, Vecino vecino, Dialogo dialogo, boolean deLejos) {
        this.jugador = jugador;
        this.vecino = vecino;
        this.deLejos = deLejos;
        this.contexto = new ContextoDelJuego(jugador, vecino);
        this.conversacion = new Conversacion(dialogo, contexto);
        this.pantalla = dialogo.enChat() && !Ajustes.SIEMPRE_EN_VENTANA.get() ? new EnElChat(this) : new EnVentana(this);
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
        anotarLoOcurrido();
        List<Component> ocurrido = porEnsenar.stream().<Component>map(una -> Formato.leer(List.of(una), jugador.registryAccess())).toList();
        porEnsenar.clear();
        pantalla.ocurrio(ocurrido);
        pantalla.mostrar(turno);
        Recordador.anotar(this, turno.dichos());
        if (pantalla instanceof EnVentana) {
            PacketDistributor.sendToPlayer(jugador, Recordador.deQuien(this, turno.numero(), ocurrido));
        }
        List<Oidas.Oida> oidas = new ArrayList<>();
        for (int i = 0; i < turno.dichos().size(); i++) {
            Conversacion.Dicho dicho = turno.dichos().get(i);
            oidas.addAll(RebaliaMod.oidas().oir(jugador, nombre(dicho), turno.numero(), i, dicho.trozos(), Recordador.situacion(this, dicho)));
        }
        if (!oidas.isEmpty() && pantalla instanceof EnVentana) {
            PacketDistributor.sendToPlayer(jugador, RedDeFrases.corregibles(turno.numero(), oidas));
        }
    }

    /** Lo que hizo el diálogo, como darle algo, pasa a su historial. */
    void anotarLoOcurrido() {
        List<Parte> todo = contexto.loOcurrido();
        Recordador.ocurrio(jugador, vecino, todo);
        porEnsenar.addAll(todo);
    }

    /** Está haciendo algo con la charla abierta, como corregir una frase: que no se cierre todavía. */
    void sigueAhi() {
        sinContestar = 0;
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
        if (respuesta.falta() != null && respuesta.falta().esDinero()) {
            return Component.literal("Necesitas " + Dinero.texto(respuesta.falta().cantidad()));
        }
        return respuesta.falta() == null ? null : Component.literal("Necesitas " + respuesta.falta().cantidad() + " × ")
                .append(Objetos.nombre(respuesta.falta().objeto(), jugador.registryAccess()));
    }

    /** Si lo que se dijo o se eligió lleva a una tienda, termina aquí y la abre. */
    boolean pasoAUnaTienda() {
        if (contexto.porAbrir() == null) {
            return false;
        }
        anotarLoOcurrido();
        RebaliaMod.mercado().abrir(jugador, vecino, contexto.porAbrir(), deLejos);
        return true;
    }

    /** Una vez por tick. Devuelve false cuando se debe terminar. */
    boolean sigue() {
        if (!jugador.isAlive() || jugador.hasDisconnected() || jugador.isSpectator()
                || pantalla.tick()) {
            return false;
        }
        if (++sinContestar > Ajustes.ESPERA_DE_RESPUESTA.get() * 20) {
            despedirse();
            return false;
        }
        if (deLejos) {
            return true;
        }
        if (!estanCerca(jugador, vecino)) {
            return false;
        }
        presentes.stream().filter(uno -> estanCerca(jugador, uno)).forEach(uno -> uno.atender(jugador));
        return true;
    }

    /** El jugador lleva rato sin decir nada: se lo dice, para que se entienda por qué se va. */
    private void despedirse() {
        if (contexto.hablando() == null || !estanCerca(jugador, vecino)) {
            return;
        }
        List<Trozo> trozos = contexto.hablando().trozos(List.of("cierre"));
        if (!trozos.isEmpty()) {
            RebaliaMod.ambiente().decir(vecino, jugador, Red.Decir.FRASE, null, trozos);
        }
    }

    /** Si ese jugador puede hablar con ese NPC sin gritar. */
    public static boolean estanCerca(ServerPlayer jugador, Vecino uno) {
        double distancia = Ajustes.DISTANCIA_PARA_HABLAR.get();
        return uno.cuerpo() != null && uno.cuerpo().isAlive() && uno.cuerpo().animo() == Animo.TRANQUILO && uno.cuerpo().level() == jugador.level()
                && uno.cuerpo().distanceToSqr(jugador) <= distancia * distancia;
    }
}
