package rebalia.mod.charla;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.server.level.ServerPlayer;
import rebalia.mod.mente.Parentesco;
import rebalia.mod.mente.Resultado;
import rebalia.mod.poblacion.Vecino;

/** Lo que se dicen dos vecinos con mente, armado con {@link rebalia.mod.dialogo.Piezas}: un chisme, o un padre con su hijo. */
final class Decires {
    private Decires() {
    }

    /**
     * @return una línea de cada quien, por turnos, o vacía si ese chisme se cuenta de otra manera
     */
    static List<String> chisme(ServerPlayer jugador, Vecino cuenta, Vecino oye, Resultado.Platica platica) {
        if (platica.cuenta().isEmpty()) {
            return List.of();
        }
        var uno = new ContextoDelJuego(jugador, cuenta, oye, platica.cuenta()).hablando();
        var otro = new ContextoDelJuego(jugador, oye, cuenta, platica.oye()).hablando();
        return completa(uno.decir(List.of("v_abre", "v_cuenta")), otro.decir(List.of("v_oye")), uno.decir(List.of("v_cierra")));
    }

    /** Vacía si ese no es su hijo, o si ya es grande: a un adulto nadie le pregunta si se lavó la cara. */
    static List<String> conSuHijo(ServerPlayer jugador, Vecino mayor, Vecino hijo) {
        var mentes = mayor.poblacion().mentes();
        if (mentes.de(mayor) == null || mentes.de(hijo) == null || mentes.interior(mayor, hijo).lazo().es() != Parentesco.HIJOS
                || mentes.de(hijo).esAdulto()) {
            return List.of();
        }
        String es = Parentesco.PADRES.palabra(mentes.pueblo().quien(mentes.de(mayor).persona()).mujer());
        var uno = new ContextoDelJuego(jugador, mayor, hijo, Map.of("soy", es)).hablando();
        var otro = new ContextoDelJuego(jugador, hijo, mayor, Map.of("habla_con", es)).hablando();
        return completa(uno.decir(List.of("p_abre")), otro.decir(List.of("p_hijo")), uno.decir(List.of("p_sigue")), otro.decir(List.of("p_fin")));
    }

    /** Si a alguno le falta qué decir, la plática no se entendería. */
    private static List<String> completa(String... lineas) {
        List<String> todas = Arrays.asList(lineas);
        return todas.stream().allMatch(Objects::nonNull) ? List.copyOf(todas) : List.of();
    }
}
