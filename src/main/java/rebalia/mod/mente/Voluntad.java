package rebalia.mod.mente;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import rebalia.mod.datos.Actividad;

/**
 * Lo que cada quien decide hacer por su cuenta: ver a un amigo, pedir perdón, reclamar algo, rezar o encerrarse si ya no puede
 * más. Piensa una vez por hora del juego, y pocos a la vez, para que el pueblo no se quede sin gente en su lugar.
 */
public final class Voluntad {
    /** Con menos que esto, de 100, algo ya hace falta. */
    private static final double HACE_FALTA = 42;
    private static final double GANAS = 0.4;
    /** En cada hora libre, ir a ver a alguien nada más por gusto. */
    private static final double POR_GUSTO = 0.08;
    private static final double GANAS_DE_CUMPLIR = 0.5;
    private static final double DESAHOGO = 0.45;
    private static final int POR_DIA = 2;
    /** De cada cuántos vecinos puede andar uno en lo suyo. */
    private static final int DE_CADA = 6;
    private static final int METAS = 5;
    private static final long VENCE = 5 * Calendario.DIA;
    private static final double LO_QUIERE = 30;
    private static final double LE_DURA_EL_ENOJO = 25;
    private static final double GRITA = 0.15;
    private static final double SE_DESCUIDA = 60;

    /** Lo que hay que saber del mundo para decidir. */
    public interface Mapa {
        /** Si a esa hora puede dejar lo que le toca. Quien vive para una sola cosa, nunca. */
        boolean libre(String persona, long hora, boolean urgente);

        /** El punto donde alguien estará quieto a esa hora, si el otro puede llegar caminando, o null. */
        String donde(String persona, String quienVa, long hora);

        String casa(String persona);

        /** Los puntos a los que puede ir por eso. */
        List<String> para(String persona, Necesidad cual);
    }

    private final Comunidad pueblo;

    Voluntad(Comunidad pueblo) {
        this.pueblo = pueblo;
    }

    /**
     * @param hora la del mundo
     * @return quienes acaban de decidir algo
     */
    public List<Mente> decidir(Mapa mapa, long hora) {
        List<Mente> decidieron = new ArrayList<>();
        long ocupados = pueblo.mentes.values().stream().filter(una -> una.enSuyo(hora) != null).count();
        long caben = Math.max(2, pueblo.mentes.size() / DE_CADA);
        List<Mente> todos = new ArrayList<>(pueblo.mentes.values());
        Collections.shuffle(todos, pueblo.azar);
        for (Mente una : todos) {
            if (!pueblo.esta(una.persona) || una.cambios.stream().anyMatch(suyo -> suyo.hasta() > hora)
                    || una.cambios.stream().filter(suyo -> suyo.desde() > hora - Calendario.DIA).count() >= POR_DIA) {
                continue;
            }
            Cambio nuevo = una.estaEnCrisis() ? desahogarse(una, mapa, hora) : ocupados < caben ? loQueQuiere(una, mapa, hora) : null;
            if (nuevo != null) {
                una.cambios.removeIf(suyo -> suyo.hasta() < hora - Calendario.DIA);
                una.cambios.add(nuevo);
                decidieron.add(una);
                ocupados++;
            }
        }
        return decidieron;
    }

    /** Que alguien haga eso, aunque no se le haya ocurrido. */
    public void mandar(Mente una, Cambio que) {
        una.cambios.add(que);
    }

    private Cambio desahogarse(Mente una, Mapa mapa, long hora) {
        if (pueblo.azar.nextDouble() > DESAHOGO) {
            return null;
        }
        if (!una.caracter.bajo(Rasgo.SOCIABLE)) {
            String confidente = una.lazos.keySet().stream().filter(otra -> pueblo.esta(otra) && una.aprecio(otra, pueblo.calendario) > LO_QUIERE)
                    .max(Comparator.comparingDouble(otra -> una.lazo(otra, pueblo.calendario).confianza())).orElse(null);
            Cambio va = confidente == null ? null : ver(una, Proposito.CONSUELO, confidente, mapa, hora, true);
            if (va != null) {
                return va;
            }
        }
        return ir(una, Proposito.ENCERRARSE, mapa.casa(una.persona), mapa, hora, true);
    }

    private Cambio loQueQuiere(Mente una, Mapa mapa, long hora) {
        if (una.meta != null && !una.meta.sigue(pueblo.calendario.ahora())) {
            una.meta = null;
        }
        if (una.meta != null && pueblo.azar.nextDouble() < GANAS_DE_CUMPLIR) {
            Cambio va = ver(una, una.meta.que(), una.meta.con(), mapa, hora, false);
            if (va != null) {
                una.meta = una.meta.otraVez();
                return va;
            }
        }
        Necesidad falta = null;
        double menor = HACE_FALTA;
        for (Necesidad cual : Necesidad.values()) {
            double nivel = una.nivel(cual, pueblo.calendario);
            if (nivel < menor) {
                menor = nivel;
                falta = cual;
            }
        }
        if (pueblo.azar.nextDouble() < POR_GUSTO * una.caracter.fuerza(Rasgo.SOCIABLE)) {
            return visitar(una, pueblo.azar.nextInt(3) == 0, mapa, hora);
        }
        if (falta == null || pueblo.azar.nextDouble() > GANAS * (1.2 - menor / HACE_FALTA)) {
            return null;
        }
        return switch (falta) {
            case COMPANIA -> visitar(una, false, mapa, hora);
            case FAMILIA -> visitar(una, true, mapa, hora);
            case TRANQUILIDAD -> irA(una, Proposito.CALMA, falta, mapa, hora);
            case NOVEDAD -> irA(una, Proposito.NOVEDAD, falta, mapa, hora);
            case FE -> una.fe == null ? null : irA(una, Proposito.REZO, falta, mapa, hora);
        };
    }

    private Cambio visitar(Mente una, boolean familia, Mapa mapa, long hora) {
        List<String> queridos = una.lazos.entrySet().stream().filter(par -> par.getValue().esFamilia() == familia && pueblo.esta(par.getKey())
                && una.aprecio(par.getKey(), pueblo.calendario) > (familia ? 0 : LO_QUIERE)).map(Map.Entry::getKey).toList();
        return queridos.isEmpty() ? null : ver(una, Proposito.VISITA, queridos.get(pueblo.azar.nextInt(queridos.size())), mapa, hora, false);
    }

    private Cambio ver(Mente una, Proposito que, String aQuien, Mapa mapa, long hora, boolean urgente) {
        return ir(una, que, mapa.donde(aQuien, una.persona, hora + Calendario.HORA), aQuien, mapa, hora, urgente);
    }

    private Cambio irA(Mente una, Proposito que, Necesidad falta, Mapa mapa, long hora) {
        List<String> puede = mapa.para(una.persona, falta);
        return puede.isEmpty() ? null : ir(una, que, puede.get(pueblo.azar.nextInt(puede.size())), mapa, hora, false);
    }

    private Cambio ir(Mente una, Proposito que, String punto, Mapa mapa, long hora, boolean urgente) {
        return ir(una, que, punto, null, mapa, hora, urgente);
    }

    private Cambio ir(Mente una, Proposito que, String punto, String con, Mapa mapa, long hora, boolean urgente) {
        // No de golpe: se le ocurre, y al rato va.
        long desde = hora + 150 + pueblo.azar.nextInt(500);
        if (punto == null || !mapa.libre(una.persona, desde, urgente)) {
            return null;
        }
        return new Cambio(desde, desde + 2000 + pueblo.azar.nextInt(1000), punto, Actividad.ESPERAR,
                que.motivo(con == null ? "" : pueblo.quien(con).primero()), con, urgente, que);
    }

    // ---- Al llegar ----

    /**
     * Están juntos ahora: quien iba a ver a otro le dice lo que le iba a decir.
     *
     * @param hora la del mundo
     */
    public void seVieron(List<String> juntos, long hora) {
        for (String persona : juntos) {
            Mente una = pueblo.mentes.get(persona);
            Cambio suyo = una == null ? null : una.enSuyo(hora);
            if (suyo != null && suyo.con() != null && juntos.contains(suyo.con()) && una.atendido != suyo.desde() && pueblo.esta(suyo.con())) {
                una.atendido = suyo.desde();
                cumplir(una, pueblo.mentes.get(suyo.con()), suyo.que());
            } else if (una != null && una.estaEnCrisis() && una.caracter.de(Rasgo.GENIO) > SE_DESCUIDA && pueblo.azar.nextDouble() < GRITA) {
                juntos.stream().filter(otra -> !otra.equals(persona) && pueblo.esta(otra)).findFirst().ifPresent(otra -> {
                    pueblo.paso("grito", persona, otra, juntos);
                    calmar(una, 50);
                });
            }
        }
    }

    private void cumplir(Mente una, Mente otra, Proposito que) {
        switch (que) {
            case VISITA -> pueblo.paso("visita", una.persona, otra.persona, List.of());
            case DISCULPA -> pueblo.paso("disculpa", una.persona, otra.persona, List.of());
            case RECLAMO -> {
                // Quien no es orgulloso reconoce lo que hizo; si no, discuten.
                if (pueblo.azar.nextDouble() < 0.5 + otra.caracter.inclina(Rasgo.BONDAD) * 0.3 - otra.caracter.inclina(Rasgo.ORGULLO) * 0.3) {
                    pueblo.paso("disculpa", otra.persona, una.persona, List.of());
                } else {
                    pueblo.pelearse(una, otra);
                }
            }
            case CONSUELO -> {
                if (otra.aprecio(una.persona, pueblo.calendario) > 0) {
                    pueblo.paso("consuelo", otra.persona, una.persona, List.of());
                    calmar(una, 90);
                }
            }
            default -> { }
        }
        if (que.esMeta()) {
            una.meta = null;
        }
    }

    /** Pasó esta hora en un lugar que sirve para algo. */
    public void estuvo(String persona, List<Necesidad> sirve, boolean solo, long hora) {
        Mente una = pueblo.mentes.get(persona);
        if (una == null) {
            return;
        }
        if (sirve.contains(Necesidad.FE) && una.fe != null && una.nivel(Necesidad.FE, pueblo.calendario) < SE_DESCUIDA) {
            pueblo.paso("rezo", null, persona, List.of());
        }
        for (Necesidad cual : sirve) {
            una.satisfacer(cual, pueblo.calendario);
        }
        if (solo || sirve.contains(Necesidad.TRANQUILIDAD)) {
            una.satisfacer(Necesidad.TRANQUILIDAD, pueblo.calendario);
            Cambio suyo = una.enSuyo(hora);
            calmar(una, suyo != null && suyo.que() == Proposito.ENCERRARSE ? 40 : sirve.contains(Necesidad.TRANQUILIDAD) ? 15 : 0);
        }
    }

    private static void calmar(Mente una, double cuanto) {
        una.estres = Math.max(0, una.estres - cuanto);
    }

    // ---- Proponerse algo ----

    /** Una vez por día. */
    void amanece() {
        long ahora = pueblo.calendario.ahora();
        long metas = pueblo.mentes.values().stream().filter(una -> una.meta != null && una.meta.sigue(ahora)).count();
        for (Mente una : pueblo.mentes.values()) {
            if (metas >= METAS) {
                return;
            }
            if (una.meta == null && pueblo.esta(una.persona)) {
                una.meta = proponerse(una, ahora);
                metas += una.meta == null ? 0 : 1;
            }
        }
    }

    private Meta proponerse(Mente una, long ahora) {
        for (Suceso uno : pueblo.sucesos.values()) {
            if (una.persona.equals(uno.autor()) && uno.victima() != null && pueblo.esta(uno.victima()) && ahora - uno.cuando() < VENCE
                    && pueblo.hechos().get(uno.acto()).dano() > 0 && pueblo.mentes.get(uno.victima()).aprecio(una.persona, pueblo.calendario) < 0
                    && pueblo.azar.nextDouble() < 0.3 + una.caracter.inclina(Rasgo.BONDAD) * 0.3 - una.caracter.inclina(Rasgo.ORGULLO) * 0.3) {
                return new Meta(Proposito.DISCULPA, uno.victima(), 0, ahora + VENCE);
            }
        }
        for (Vivencia cosa : una.vivencias) {
            if (cosa.via() == Vivencia.Via.VIVIDO && cosa.quien() != null && pueblo.esta(cosa.quien()) && cosa.emocion().es("enojo")
                    && una.intensidad(cosa, pueblo.calendario) > LE_DURA_EL_ENOJO && pueblo.azar.nextDouble() < 0.25 + una.caracter.inclina(Rasgo.GENIO) * 0.4) {
                return new Meta(Proposito.RECLAMO, cosa.quien(), 0, ahora + VENCE);
            }
        }
        return null;
    }
}
