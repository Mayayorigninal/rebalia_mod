package rebalia.mod.dialogo;

import java.util.ArrayList;
import java.util.List;
import rebalia.mod.mente.AccionDelMenu;
import rebalia.mod.mente.Intento;

/** Lo que el jugador le puede hacer a quien le habla, aparte de contestarle: abrazarlo, contarle un chiste, insultarlo. */
public final class Menu {
    /** Desde aquí se numeran, para que ninguna se confunda con una respuesta. */
    public static final int PRIMERA = 1000;

    /**
     * @param numero lo que se manda al elegirla
     * @param motivo por qué todavía no se puede, o null
     */
    public record Accion(int numero, String id, AccionDelMenu.Grupo grupo, String nombre, String motivo) {
    }

    private Menu() {
    }

    /** Vacía si no tiene mente, o si su archivo dice que no platica. */
    static List<Accion> de(Contexto contexto) {
        if (contexto.hablando() == null || !contexto.platica()) {
            return List.of();
        }
        List<Accion> todas = new ArrayList<>();
        List<AccionDelMenu> enOrden = enOrden(contexto);
        contexto.interior().menu().forEach((una, motivo) ->
                todas.add(new Accion(PRIMERA + enOrden.indexOf(una), una.id(), una.grupo(), una.nombre(), motivo)));
        return List.copyOf(todas);
    }

    private static List<AccionDelMenu> enOrden(Contexto contexto) {
        return List.copyOf(contexto.interior().pueblo().costumbres().acciones().values());
    }

    /** @return lo que contesta, o null si no se puede hacer */
    static Conversacion.Dicho hacer(int numero, Contexto contexto) {
        List<AccionDelMenu> todas = enOrden(contexto);
        if (contexto.hablando() == null || !contexto.platica() || numero - PRIMERA >= todas.size()) {
            return null;
        }
        AccionDelMenu cual = todas.get(numero - PRIMERA);
        Intento sale = Intento.hacer(cual, contexto.interior(), contexto.mirones(), contexto.azar(1000) / 1000.0);
        if (sale == null) {
            return null;
        }
        contexto.ocurrio(cual.ocurrio(sale.fin(), contexto.nombreDelNpc()));
        Hablando hablando = contexto.hablando();
        hablando.contesta(cual.id(), sale.fin().nombre());
        var estaba = AlDecirlo.comoEsta(contexto.interior());
        List<Trozo> dice = hablando.trozos(List.of(LectorDePiezas.A_UNA_ACCION));
        return dice.isEmpty() ? Conversacion.Dicho.NADA : Conversacion.Dicho.de(null, null, dice, estaba);
    }
}
