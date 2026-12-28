package rebalia.mod.charla;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;
import rebalia.mod.datos.Actividad;
import rebalia.mod.dialogo.Conversacion;
import rebalia.mod.dialogo.Dialogo;
import rebalia.mod.dialogo.Parte;
import rebalia.mod.editor.Editores;
import rebalia.mod.editor.Mesa;
import rebalia.mod.entidad.Animo;
import rebalia.mod.poblacion.Vecino;

/** Quién está hablando con quién en este momento. Cada jugador tiene una sola charla a la vez. */
public final class Charlas {
    private final Map<UUID, Charla> abiertas = new HashMap<>();

    /** El jugador hizo clic en ese NPC. Agachado y con permiso, abre el editor. */
    public void tocar(ServerPlayer jugador, Vecino vecino) {
        if (jugador.isShiftKeyDown() && Editores.puede(jugador)) {
            Mesa.abrir(jugador, vecino.poblacion().datos().archivoDelNpc(vecino.ficha().id()));
            return;
        }
        if (jugador.isSpectator() || vecino.ficha().dialogo() == null && vecino.ficha().tienda() == null) {
            return;
        }
        if (vecino.cuerpo().animo() != Animo.TRANQUILO) {
            jugador.displayClientMessage(Component.literal(vecino.ficha().nombre() + " no puede atenderte ahora"), true);
            return;
        }
        boolean dormido = vecino.cuerpo().actividad() == Actividad.DORMIR;
        if (!dormido && seNiega(jugador, vecino)) {
            Charla nueva = new Charla(jugador, vecino, vecino.poblacion().datos().reglas().dialogo(), false);
            if (Charla.estanCerca(jugador, vecino)) {
                empezar(nueva, nueva.conversacion.irA(Dialogo.OFENDIDO));
            }
            return;
        }
        if (vecino.ficha().dialogo() == null) {
            comprar(jugador, vecino);
            return;
        }
        Charla actual = abiertas.get(jugador.getUUID());
        if (actual != null && actual.vecino == vecino && actual.pantalla.apurar()) {
            return;
        }
        Charla nueva = new Charla(jugador, vecino, vecino.ficha().dialogo(), false);
        if (!Charla.estanCerca(jugador, vecino) || !empezar(nueva, nueva.conversacion.empezar(dormido))) {
            jugador.displayClientMessage(Component.literal(vecino.ficha().nombre()
                    + (dormido ? " está durmiendo" : " no tiene nada que decir ahora")), true);
        }
    }

    /** Quien tiene mente y está muy ofendido no atiende, venda lo que venda. Siempre se le puede pedir perdón. */
    private static boolean seNiega(ServerPlayer jugador, Vecino vecino) {
        var interior = Ajustes.SE_NIEGAN.get() ? vecino.poblacion().mentes().interior(vecino, jugador) : null;
        return interior != null && interior.estaOfendido() && vecino.poblacion().datos().reglas().dialogo().partes().containsKey(Dialogo.OFENDIDO);
    }

    /** Sin diálogo, va directo a su tienda. */
    private static void comprar(ServerPlayer jugador, Vecino vecino) {
        if (vecino.cuerpo().actividad() == Actividad.DORMIR) {
            jugador.displayClientMessage(Component.literal(vecino.ficha().nombre() + " está durmiendo"), true);
        } else {
            RebaliaMod.mercado().abrir(jugador, vecino, vecino.ficha().tienda(), false);
        }
    }

    /**
     * Empieza sin que estén cerca, para probar un diálogo.
     *
     * @param parte por dónde empezar, o null para seguir su «entrada»
     * @return false si no hay nada que decir
     */
    public boolean hablarDeLejos(ServerPlayer jugador, Vecino vecino, String parte) {
        Charla nueva = new Charla(jugador, vecino, vecino.ficha().dialogo(), true);
        return empezar(nueva, parte == null ? nueva.conversacion.empezar(false) : nueva.conversacion.irA(parte));
    }

    private boolean empezar(Charla nueva, Conversacion.Turno turno) {
        if (turno == null) {
            return false;
        }
        Charla anterior = abiertas.put(nueva.jugador.getUUID(), nueva);
        if (anterior != null) {
            anterior.pantalla.terminar(nueva.jugador);
        }
        if (nueva.pasoAUnaTienda()) {
            abiertas.remove(nueva.jugador.getUUID());
            return true;
        }
        nueva.mostrar(turno);
        return true;
    }

    /** Devuelve false si esa pregunta ya no está abierta. */
    public boolean contestar(ServerPlayer jugador, int turno, int opcion) {
        Charla charla = abiertas.get(jugador.getUUID());
        Conversacion.Turno actual = charla == null ? null : charla.conversacion.turno();
        if (actual == null || actual.numero() != turno || charla.jugador != jugador) {
            return false;
        }
        if (opcion == Red.CERRAR) {
            abiertas.remove(jugador.getUUID());
            return true;
        }
        Conversacion.Turno sigue = charla.conversacion.elegir(turno, opcion);
        if (sigue == actual) {
            return true;
        }
        if (sigue == null || !sigue.dichos().isEmpty()) {
            actual.respuestas().stream().filter(una -> una.opcion() == opcion).findFirst()
                    .ifPresent(una -> eligio(charla, una.texto()));
            charla.anotarLoOcurrido();
        }
        // Un comando del diálogo pudo cerrar esta charla o abrir otra.
        if (abiertas.get(jugador.getUUID()) != charla) {
            return true;
        }
        if (charla.contexto.porAbrir() != null) {
            terminar(charla);
            charla.pasoAUnaTienda();
        } else if (sigue == null) {
            terminar(charla);
        } else {
            charla.mostrar(sigue);
        }
        return true;
    }

    private static void eligio(Charla charla, String texto) {
        charla.pantalla.eligio(texto);
        Recordador.contesto(charla, texto);
    }

    /** Pasó algo entre los dos sin que el diálogo lo hiciera. */
    void ocurrio(ServerPlayer jugador, Vecino vecino, Parte que) {
        Charla suya = abiertas.get(jugador.getUUID());
        if (suya != null && suya.vecino == vecino) {
            suya.porEnsenar.add(que);
        }
    }

    /** No ha contestado, pero está leyendo o corrigiendo lo que le dijeron. */
    public void sigueAhi(ServerPlayer jugador) {
        Charla suya = abiertas.get(jugador.getUUID());
        if (suya != null) {
            suya.sigueAhi();
        }
    }

    public void tick() {
        for (Charla charla : List.copyOf(abiertas.values())) {
            if (!charla.sigue()) {
                terminar(charla);
            }
        }
    }

    private void terminar(Charla charla) {
        abiertas.remove(charla.jugador.getUUID(), charla);
        if (!charla.jugador.hasDisconnected()) {
            charla.pantalla.terminar(charla.jugador);
        }
    }

    public boolean estaHablando(ServerPlayer jugador) {
        return abiertas.containsKey(jugador.getUUID());
    }
}
