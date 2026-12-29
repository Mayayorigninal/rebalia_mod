package rebalia.mod.charla;

import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import rebalia.mod.dialogo.Trozo;
import rebalia.mod.mente.Parentesco;
import rebalia.mod.mente.Resultado;
import rebalia.mod.poblacion.Vecino;

/**
 * Lo que dicen los vecinos con mente cuando no le hablan a un jugador, armado con {@link rebalia.mod.dialogo.Piezas}: un chisme, un
 * padre con su hijo y lo que escriben en la red social.
 */
public final class Decires {
    private Decires() {
    }

    /**
     * @return una línea de cada quien, por turnos, o vacía si ese chisme se cuenta de otra manera
     */
    static List<List<Trozo>> chisme(ServerPlayer jugador, Vecino cuenta, Vecino oye, Resultado.Platica platica) {
        if (platica.cuenta().isEmpty()) {
            return List.of();
        }
        var uno = new ContextoDelJuego(jugador, cuenta, oye, platica.cuenta()).hablando();
        var otro = new ContextoDelJuego(jugador, oye, cuenta, platica.oye()).hablando();
        return completa(List.of(uno.trozos(List.of("v_abre", "v_cuenta")), otro.trozos(List.of("v_oye")), uno.trozos(List.of("v_cierra"))));
    }

    /** Vacía si ese no es su hijo, o si ya es grande: a un adulto nadie le pregunta si se lavó la cara. */
    static List<List<Trozo>> conSuHijo(ServerPlayer jugador, Vecino mayor, Vecino hijo) {
        var mentes = mayor.poblacion().mentes();
        if (mentes.de(mayor) == null || mentes.de(hijo) == null || mentes.interior(mayor, hijo).lazo().es() != Parentesco.HIJOS
                || mentes.de(hijo).esAdulto()) {
            return List.of();
        }
        String es = Parentesco.PADRES.palabra(mentes.pueblo().quien(mentes.de(mayor).persona()).mujer());
        var uno = new ContextoDelJuego(jugador, mayor, hijo, Map.of("soy", es)).hablando();
        var otro = new ContextoDelJuego(jugador, hijo, mayor, Map.of("habla_con", es)).hablando();
        return completa(List.of(uno.trozos(List.of("p_abre")), otro.trozos(List.of("p_hijo")), uno.trozos(List.of("p_sigue")), otro.trozos(List.of("p_fin"))));
    }

    // ---- La red social ----

    /**
     * Algo de su día, que va a leer todo el mundo. Lo cuenta como si hablara solo: así no se repite, y no trata a nadie en particular.
     *
     * @param jugador cualquiera que esté conectado
     * @return null si no tiene nada que contar
     */
    public static String publica(ServerPlayer jugador, Vecino quien) {
        return juntos(new ContextoDelJuego(jugador, quien, quien, Map.of()), "publica");
    }

    /** @param trae «foto», «video» o «texto» */
    public static String comenta(ServerPlayer jugador, Vecino quien, String trae) {
        return juntos(new ContextoDelJuego(jugador, quien, null, Map.of("trae", trae)), "comenta");
    }

    /** A lo que publicó otro vecino. */
    public static String responde(ServerPlayer jugador, Vecino quien, Vecino otro) {
        return juntos(new ContextoDelJuego(jugador, quien, otro, Map.of()), "responde");
    }

    private static String juntos(ContextoDelJuego contexto, String momento) {
        List<Trozo> trozos = contexto.hablando().trozos(List.of(momento));
        return trozos.isEmpty() ? null : Trozo.juntar(trozos);
    }

    /** Si a alguno le falta qué decir, la plática no se entendería. */
    private static List<List<Trozo>> completa(List<List<Trozo>> lineas) {
        return lineas.stream().noneMatch(List::isEmpty) ? lineas : List.of();
    }
}
