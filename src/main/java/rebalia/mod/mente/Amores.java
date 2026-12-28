package rebalia.mod.mente;

import java.util.List;
import java.util.Map;

/**
 * Lo que cuesta enamorarse, para algunos: la pareja que se entera, la familia que no quiere, quien también le quería. Nada de
 * esto cuesta dinero ni cárcel, y los celos nunca acaban a golpes. Lo que cada quien le quiere decir al jugador queda en
 * {@link Mente#avisos}, con el nombre de su momento en los archivos de piezas.
 */
final class Amores {
    /** Alguien se enamoró: lo que se cuenta en el pueblo. */
    static final String AMORIO = "amorio";
    private static final String SEPARACION = "separacion";
    /** Desde aquí le gusta de verdad. */
    static final double ENAMORA = 40;
    private static final double YA_LO_RESPETA = 25;
    private static final double YA_NO_CONFIA = -20;
    private static final int DIAS_SIN_CONFIAR = 5;
    private static final double LO_QUERIA = 50;
    /** Un poco de mala fama la tiene cualquiera. */
    private static final double MAL_VISTO = -5;

    private final Comunidad pueblo;

    Amores(Comunidad pueblo) {
        this.pueblo = pueblo;
    }

    /** Si alguien de su familia no quiere verlos juntos. Entonces le cuesta el doble enamorarse. */
    boolean seOponen(Mente quien, String otra) {
        return pueblo.limites().amores() && pueblo.mentes.values().stream().anyMatch(una -> seOpone(una, quien, otra));
    }

    private boolean seOpone(Mente una, Mente quien, String otra) {
        Lazo suyo = una.lazos.get(quien.persona);
        return una.adulto && suyo != null && suyo.esFamilia() && suyo.es() != Parentesco.PAREJA && una.lazos.containsKey(otra)
                && una.lazo(otra, pueblo.calendario).respeto() < MAL_VISTO;
    }

    /** Le empezó a gustar de verdad. */
    void enamorarse(Mente quien, String otra) {
        if (!pueblo.limites().amores() || !Permiso.puedeHaberAmor(quien, otra) || quien.avisos.containsKey(AMORIO + otra)) {
            return;
        }
        quien.avisos.put(AMORIO + otra, true);
        String pareja = pareja(quien);
        if (pareja != null && !pareja.equals(otra)) {
            avisar(quien, "tiene_pareja", otra);
        }
        if (quien.fe != null && quien.devocion == Fe.Devocion.MUCHA && quien.caracter.valor("tradicion") > Rasgo.ALTO) {
            avisar(quien, "fe_opone", otra);
            quien.mover(otra, new Lazo.Cambia(0, 0, -10, 0), pueblo.calendario);
        }
        if (quien.autoridad && malaFama(otra)) {
            avisar(quien, "pueblo_murmura", otra);
            quien.mover(otra, new Lazo.Cambia(0, -10, 0, 0), pueblo.calendario);
        }
        for (Mente una : pueblo.mentes.values()) {
            if (seOpone(una, quien, otra)) {
                avisar(una, "familia_opone", otra);
            } else if (leQueria(una, quien)) {
                avisar(una, "rival_amor", otra);
                una.mover(otra, new Lazo.Cambia(-25, 0, 0, 0), pueblo.calendario);
            }
        }
        pueblo.paso(AMORIO, otra, quien.persona, pueblo.mirones(quien.persona));
    }

    /** Alguien supo de un amorío. Solo le duele así a quien es pareja de uno de los dos. */
    void seEntera(Mente quien, Suceso suceso, Version version) {
        String otra = version.culpa();
        String quienCayo = suceso.victima();
        if (!pueblo.limites().amores() || otra == null || quienCayo == null || quien.persona.equals(quienCayo) || quien.persona.equals(otra)) {
            return;
        }
        if (quienCayo.equals(pareja(quien))) {
            quien.mover(otra, new Lazo.Cambia(-40, -40, 0, 0), pueblo.calendario);
            quien.mover(quienCayo, new Lazo.Cambia(-10, -30, 0, 0), pueblo.calendario);
            avisar(quien, "celos", otra);
        } else if (otra.equals(pareja(quien))) {
            quien.mover(otra, new Lazo.Cambia(-20, -30, 0, 0), pueblo.calendario);
            avisar(quien, "tu_pareja_sabe", otra);
        }
    }

    /** Lo que cambia de un día a otro. */
    void amanece(Mente una) {
        if (!pueblo.limites().amores()) {
            return;
        }
        for (String cual : List.copyOf(una.avisos.keySet())) {
            if (cual.startsWith("familia_opone")) {
                String otra = cual.substring("familia_opone".length());
                if (una.lazo(otra, pueblo.calendario).respeto() > YA_LO_RESPETA) {
                    avisar(una, "familia_cede", otra);
                }
            }
        }
        String pareja = pareja(una);
        if (pareja == null || Personas.esJugador(pareja)) {
            return;
        }
        una.sinConfiar = una.lazo(pareja, pueblo.calendario).confianza() < YA_NO_CONFIA ? una.sinConfiar + 1 : 0;
        if (una.sinConfiar >= DIAS_SIN_CONFIAR && pueblo.esta(pareja)) {
            separar(una, pueblo.mentes.get(pareja));
        }
    }

    private void separar(Mente una, Mente otra) {
        for (Mente quien : List.of(una, otra)) {
            String de = quien == una ? otra.persona : una.persona;
            quien.lazos.computeIfPresent(de, (cual, lazo) -> lazo.con(null));
            // Su archivo todavía dice que son pareja.
            quien.separados.add(de);
            quien.sinConfiar = 0;
            for (String jugador : quien.lazos.keySet()) {
                if (Personas.esJugador(jugador) && quien.lazo(jugador, pueblo.calendario).gusta() >= ENAMORA) {
                    avisar(quien, "se_separan", jugador);
                }
            }
        }
        pueblo.paso(SEPARACION, null, una.persona, List.of());
        pueblo.paso(SEPARACION, null, otra.persona, List.of());
    }

    /** Cada cosa se dice una sola vez. */
    private static void avisar(Mente quien, String momento, String otra) {
        if (Personas.esJugador(otra)) {
            quien.avisos.putIfAbsent(momento + otra, false);
        }
    }

    private static String pareja(Mente quien) {
        return quien.lazos.entrySet().stream().filter(par -> par.getValue().es() == Parentesco.PAREJA).map(Map.Entry::getKey).findFirst().orElse(null);
    }

    /** A quien más quiere fuera de su familia es a esa persona, y no tiene a nadie. */
    private boolean leQueria(Mente una, Mente quien) {
        if (una == quien || pareja(una) != null || !Permiso.puedeHaberAmor(una, quien.persona) || !quien.adulto
                || una.aprecio(quien.persona, pueblo.calendario) < LO_QUERIA) {
            return false;
        }
        double suyo = una.aprecio(quien.persona, pueblo.calendario);
        return una.lazos.entrySet().stream().allMatch(par -> par.getValue().esFamilia() || una.aprecio(par.getKey(), pueblo.calendario) <= suyo);
    }

    /** Si alguien lo vio hacer algo malo. */
    private boolean malaFama(String otra) {
        return pueblo.mentes.values().stream().flatMap(una -> una.versiones.values().stream())
                .anyMatch(una -> una.acusa(otra) && pueblo.hechos().get(pueblo.sucesos.get(una.suceso()).acto()).dano() > 0);
    }
}
