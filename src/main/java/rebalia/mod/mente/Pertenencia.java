package rebalia.mod.mente;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeSet;
import rebalia.mod.datos.Semilla;

/**
 * Lo que alguien es por ser de un grupo. Se calcula otra vez cada que cambian los archivos o las familias, siempre igual, y no
 * se guarda. Aquí se sumarán también la especie y la facción.
 */
final class Pertenencia {
    /** De un pueblo grande, cuántos no creen en lo mismo que los demás. En uno chico, nadie. */
    private static final double DE_OTRA_FE = 0.12;
    private static final int PUEBLO_CHICO = 20;
    /** Hasta esta edad se habla como niño. */
    private static final int NINEZ = 12;
    private static final double POR_PERSONA = 0.004;

    private Pertenencia() {
    }

    static void repartir(Map<String, Mente> mentes, Map<String, Alma> almas, Costumbres costumbres) {
        familias(mentes);
        List<Fe> otras = costumbres.fes().values().stream().filter(una -> !una.principal()).toList();
        double fuera = Math.min(DE_OTRA_FE, Math.max(0, (mentes.size() - PUEBLO_CHICO) * POR_PERSONA));
        for (Mente una : mentes.values()) {
            Alma alma = almas.getOrDefault(Personas.id(una.persona), Alma.COMUN);
            // Toda la familia cree en lo mismo.
            Random azar = Semilla.azar(una.familia, 73);
            double suerte = azar.nextDouble();
            una.fe = suerte >= fuera ? costumbres.principal() : suerte < fuera / 2 && !otras.isEmpty() ? otras.get(azar.nextInt(otras.size())) : null;
            if (alma.fe() != null) {
                una.fe = costumbres.fes().get(alma.fe());
            }
            double cuanta = Semilla.azar(una.persona, 79).nextDouble();
            una.devocion = alma.devocion() != null ? alma.devocion()
                    : cuanta < 0.25 ? Fe.Devocion.MUCHA : cuanta < 0.8 ? Fe.Devocion.NORMAL : Fe.Devocion.POCA;
            List<Capa> capas = new ArrayList<>();
            capas.add(una.familia.equals(una.persona) && una.lazos.values().stream().noneMatch(Lazo::esFamilia) ? Capa.NADA
                    : deFamilia(una.familia, costumbres));
            capas.add(una.fe == null ? Capa.NADA : una.fe.capa().por(una.devocion.cuanto));
            una.caracter = una.propio.mas(capas);
            una.voz = alma.voz() != null ? alma.voz() : alma.edad() >= 0 && alma.edad() < NINEZ ? Voz.NINO : Voz.de(una.caracter);
            una.anhelo = alma.anhelo();
            una.romance = alma.romance();
        }
    }

    /** Quienes se dicen familia, y las familias de esos, son una sola. */
    private static void familias(Map<String, Mente> mentes) {
        Map<String, String> de = new HashMap<>();
        for (Mente una : mentes.values()) {
            una.lazos.forEach((otra, lazo) -> {
                if (lazo.esFamilia() && mentes.containsKey(otra)) {
                    String a = raiz(de, una.persona);
                    String b = raiz(de, otra);
                    de.put(a.compareTo(b) < 0 ? b : a, a.compareTo(b) < 0 ? a : b);
                }
            });
        }
        mentes.values().forEach(una -> una.familia = raiz(de, una.persona));
    }

    private static String raiz(Map<String, String> de, String persona) {
        String cual = persona;
        while (!de.getOrDefault(cual, cual).equals(cual)) {
            cual = de.get(cual);
        }
        return cual;
    }

    /** Cada familia tiene algo que valora más que las demás, y algo que menos. */
    private static Capa deFamilia(String familia, Costumbres costumbres) {
        List<String> valores = List.copyOf(new TreeSet<>(costumbres.valores().keySet()));
        if (valores.isEmpty()) {
            return Capa.NADA;
        }
        Random azar = Semilla.azar(familia, 71);
        Map<String, Double> suyos = new HashMap<>();
        suyos.put(valores.get(azar.nextInt(valores.size())), -10.0);
        suyos.put(valores.get(azar.nextInt(valores.size())), 15.0);
        return new Capa(Map.of(), suyos);
    }
}
