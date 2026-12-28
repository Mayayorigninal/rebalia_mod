package rebalia.mod.mente;

import java.util.Comparator;
import java.util.Objects;

/** Lo que se cuenta de boca en boca, cómo se deforma y quién lo cree. */
final class Chismes {
    /** De cada plática en que cabe un chisme, en cuántas sale. Más, y todo el pueblo sabe todo al día siguiente. */
    private static final double SALE_EL_TEMA = 0.34;
    /** Cuánto queda del interés cada día. */
    private static final double SIGUE_SIENDO_TEMA = 0.7;
    /** Quien solo lo oyó, y no lo vio, lo repite menos. */
    private static final double DE_OIDAS = 0.7;
    /** Con menos confianza que esta no se le cuenta nada a nadie. */
    private static final double NO_LE_CUENTO = -20;
    private static final double EXAGERA_EL_CHISMOSO = 0.35;
    private static final double EXAGERA_CUALQUIERA = 0.06;
    /** Si oye algo más seguro que lo que sabía por esto, cambia de versión. */
    private static final double MAS_SEGURO = 10;
    /** Qué tan seguro está quien culpa a alguien sin haberlo visto. */
    static final double SOSPECHA = 70;
    private static final double DESCONFIA = -22;
    private static final double MALPENSADO = 12;

    private final Comunidad pueblo;

    Chismes(Comunidad pueblo) {
        this.pueblo = pueblo;
    }

    /** Le cuenta lo más interesante que el otro no sepa, o devuelve null. */
    Version contar(Mente quien, Mente aQuien) {
        if (quien.versiones.isEmpty() || quien.lazo(aQuien.persona, pueblo.calendario).confianza() < NO_LE_CUENTO) {
            return null;
        }
        Version mejor = null;
        for (Version una : quien.versiones.values()) {
            if (una.laCree() && !aQuien.persona.equals(una.culpa()) && !quien.persona.equals(una.culpa()) && leSirve(aQuien, una, quien.persona)
                    && (mejor == null || interesa(una) > interesa(mejor))) {
                mejor = una;
            }
        }
        double ganas = mejor == null ? 0 : interesa(mejor) * (0.45 + quien.caracter.inclina(Rasgo.SOCIABLE) * 0.5) * 2 * SALE_EL_TEMA;
        if (pueblo.azar.nextDouble() >= ganas) {
            return null;
        }
        oir(aQuien, mejor, quien);
        return mejor;
    }

    /**
     * Si no lo sabía, o se lo cuenta otra persona que está más segura. Lo que vio con sus
     * ojos nadie se lo cambia, porque de eso está segura al máximo.
     */
    private static boolean leSirve(Mente aQuien, Version nueva, String deQuien) {
        Version suya = aQuien.versiones.get(nueva.suceso());
        return suya == null || !deQuien.equals(suya.de()) && nueva.deQuien() * 0.8 > suya.deQuien() + MAS_SEGURO;
    }

    private double interesa(Version una) {
        Suceso suceso = pueblo.sucesos.get(una.suceso());
        Hecho hecho = suceso == null ? null : pueblo.hechos().get(suceso.acto());
        double dias = (double) (pueblo.calendario.ahora() - una.cuando()) / Calendario.DIA;
        double cuanto = hecho == null || dias > 12 ? 0 : hecho.seCuenta() * Math.pow(SIGUE_SIENDO_TEMA, dias);
        return una.via() == Vivencia.Via.OIDO ? cuanto * DE_OIDAS : cuanto;
    }

    private void oir(Mente quien, Version contada, Mente deQuien) {
        boolean chismoso = deQuien.caracter.bajo(Rasgo.HONRADEZ) || deQuien.caracter.de(Rasgo.SOCIABLE) > 75;
        int grado = Math.min(Version.MAS_EXAGERADO,
                contada.grado() + (pueblo.azar.nextDouble() < (chismoso ? EXAGERA_EL_CHISMOSO : EXAGERA_CUALQUIERA) ? 1 : 0));
        double confia = quien.lazo(deQuien.persona, pueblo.calendario).confianza() / 100;
        double seguro = contada.seguro() * Math.max(0, Math.min(1, 0.80 + 0.25 * confia - (grado == Version.MAS_EXAGERADO ? 0.12 : 0)));
        Version suya = quien.versiones.get(contada.suceso());
        if (suya != null && seguro <= suya.deQuien() + MAS_SEGURO) {
            return;
        }
        Suceso suceso = pueblo.sucesos.get(contada.suceso());
        Version nueva = new Version(contada.suceso(), contada.culpa(), grado, suya == null ? Vivencia.Via.OIDO : suya.via(), deQuien.persona, seguro, contada.saltos() + 1,
                pueblo.calendario.ahora());
        if (suya != null && suya.laCree() && Objects.equals(suya.culpa(), nueva.culpa())) {
            // Ya lo sentía: solo queda más seguro.
            quien.versiones.put(nueva.suceso(), nueva);
        } else {
            pueblo.enterarse(quien, pueblo.hechos().get(suceso.acto()), suceso, nueva);
        }
    }

    /** A quién culpa alguien que no vio quién fue, o null. Acusar sin pruebas es de gente malpensada. */
    String sospechoso(Mente quien) {
        if (quien.caracter.de(Rasgo.GENIO) - quien.caracter.de(Rasgo.BONDAD) <= MALPENSADO) {
            return null;
        }
        String peor = quien.lazos.keySet().stream().filter(otra -> Personas.esJugador(otra) || pueblo.esta(otra))
                .min(Comparator.comparingDouble(otra -> quien.lazo(otra, pueblo.calendario).confianza())).orElse(null);
        return peor != null && quien.lazo(peor, pueblo.calendario).confianza() < DESCONFIA ? peor : null;
    }

    /** Un chisme que ese NPC sabe y todavía no le cuenta a ese jugador, o null. No le cuenta lo que él mismo hizo. */
    Version paraContar(Mente quien, String jugador) {
        return quien.versiones.values().stream().filter(una -> una.laCree() && interesa(una) > 0 && !jugador.equals(una.culpa())
                && !jugador.equals(pueblo.sucesos.get(una.suceso()).victima()) && !quien.persona.equals(una.culpa())
                && !quien.contadas.contains(una.suceso() + jugador)).max(Comparator.comparingDouble(this::interesa)).orElse(null);
    }

    /** Ya se lo contó. */
    void contada(Mente quien, Version una, String jugador) {
        quien.contadas.add(una.suceso() + jugador);
    }
}
