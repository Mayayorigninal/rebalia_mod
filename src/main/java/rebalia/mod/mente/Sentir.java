package rebalia.mod.mente;

import java.util.EnumMap;
import java.util.Map;

/**
 * De lo que pasó a lo que alguien siente. Un mismo suceso no les duele igual a todos: cuenta a quién le pasó, qué tanto lo
 * quieren, qué les importa, cómo son y si lo vieron o se los contaron.
 */
final class Sentir {
    /** Días en que lo mismo cuenta como otra vez. */
    private static final double OTRA_VEZ = 3;
    /** Lo que pesa en un lazo algo que le pasó a otro, para que no valga más que lo propio. */
    private static final double DE_LEJOS = 0.5;
    /** A la familia le duele aunque se lleven mal. */
    private static final double FAMILIA = 0.7;
    /** Un cambio menor que este no dice nada de cómo es alguien. */
    private static final double DICE_ALGO = 8;

    /** De algo más grave que esto nadie se ríe. */
    private static final double SE_PRESTA_A_RISA = 0.5;
    /** Una buena noticia de otro alivia poco. */
    private static final double ALIVIA_LO_AJENO = 0.2;

    private final Comunidad pueblo;
    private final Mente quien;
    private final Hecho hecho;
    private final Suceso suceso;
    private final Version version;
    private final Map<Emocion, Double> emociones = new EnumMap<>(Emocion.class);
    private final boolean leToco;
    private final String culpa;
    private double fuerza;
    /** Qué tanto le importa a quién le pasó, de -1 a 1. */
    private final double cercania;
    private double bien;
    private double mal;

    private Sentir(Comunidad pueblo, Mente quien, Hecho hecho, Suceso suceso, Version version) {
        this.pueblo = pueblo;
        this.quien = quien;
        this.hecho = hecho;
        this.suceso = suceso;
        this.version = version;
        culpa = version.culpa();
        leToco = suceso.victima() == null || suceso.victima().equals(quien.persona);
        fuerza = hecho.fuerza() * version.peso();
        cercania = leToco ? 1 : cercania(suceso.victima());
    }

    private double cercania(String otra) {
        double carino = quien.aprecio(otra, pueblo.calendario) / 100;
        return quien.esFamilia(otra) ? Math.max(FAMILIA, carino) : carino;
    }

    /**
     * Alguien se entera de algo, o le pasa.
     *
     * @return lo que quedó en su memoria, o null si ni lo notó
     */
    static Vivencia de(Comunidad pueblo, Mente quien, Hecho hecho, Suceso suceso, Version version) {
        return new Sentir(pueblo, quien, hecho, suceso, version).vivir();
    }

    private void siente(Emocion cual, double cuanto) {
        if (cuanto > 0) {
            emociones.merge(cual, cuanto, Double::sum);
        }
    }

    private double es(Rasgo rasgo) {
        return quien.caracter.inclina(rasgo);
    }

    private Vivencia vivir() {
        if (leToco && hecho.id().equals("consuelo")) {
            quien.enCrisis = 0;
        }
        juzgar();
        if (leToco) {
            suyo();
        } else {
            deOtro();
        }
        if (culpa != null && !culpa.equals(quien.persona)) {
            siente(Emocion.INDIGNACION, fuerza * mal * (quien.autoridad ? 1.1 : 0.9));
            siente(quien.autoridad && hecho.violento() ? Emocion.RESPETO : Emocion.ADMIRACION, fuerza * bien * 0.7);
        }
        long ahora = pueblo.calendario.de(culpa);
        Vivencia antes = antes(ahora);
        // El mismo regalo cada vez emociona menos.
        double cansa = antes != null && hecho.cansa() ? 1 + antes.veces() : 1;
        emociones.replaceAll((cual, cuanto) -> cuanto / cansa);
        if (culpa != null && !culpa.equals(quien.persona)) {
            opinar(cansa);
        }
        if (hecho.perdona() > 0 && culpa != null) {
            quien.vivencias.replaceAll(una -> culpa.equals(una.quien()) && !una.emocion().esBuena() ? una.perdonada(1 - hecho.perdona()) : una);
        }
        return recordar(antes, ahora);
    }

    /** Si alguien así aprueba o reprueba algo, de -1 a 1. */
    static double juicio(Caracter suyo, Hecho hecho) {
        return Math.max(-1, Math.min(1, hecho.valores().entrySet().stream().mapToDouble(par -> suyo.inclina(par.getKey()) * par.getValue()).sum()));
    }

    /** Qué tan bien y qué tan mal le parece, por separado: por eso se puede quedar en medio. */
    private void juzgar() {
        for (var par : hecho.valores().entrySet()) {
            double cuanto = quien.caracter.inclina(par.getKey()) * par.getValue();
            bien += Math.max(0, cuanto);
            mal += Math.max(0, -cuanto);
        }
        bien = Math.min(1, bien);
        mal = Math.min(1, mal);
    }

    private void suyo() {
        double importa = 1 + 0.3 * Math.max(bien, mal);
        for (Hecho.Causa una : hecho.emociones()) {
            siente(una.emocion(), fuerza * importa * Math.max(0.2, Math.min(1.8, una.en(quien.caracter) * (0.85 + pueblo.azar.nextDouble() * 0.3))));
        }
    }

    private void deOtro() {
        double dano = hecho.dano();
        boolean familia = quien.esFamilia(suceso.victima());
        if (dano > 0) {
            if (cercania > 0) {
                boolean conEnojo = familia && culpa != null;
                siente(conEnojo ? Emocion.ENOJO : familia ? Emocion.TRISTEZA : Emocion.PENA,
                        fuerza * dano * cercania * (1 + 0.5 * es(conEnojo ? Rasgo.GENIO : Rasgo.BONDAD)));
            } else {
                siente(Emocion.SATISFACCION, fuerza * dano * -cercania * (1.6 - 0.8 * es(Rasgo.BONDAD)));
            }
            if (cercania < 0.3) {
                siente(Emocion.PENA, fuerza * 0.45 * Math.max(0, es(Rasgo.BONDAD)));
            }
            if (hecho.violento()) {
                siente(Emocion.MIEDO, fuerza * (0.25 + es(Rasgo.NERVIOS) - es(Rasgo.VALOR)) * 0.8);
                siente(Emocion.VERGUENZA, quien.autoridad ? fuerza * 0.35 * (1 + es(Rasgo.ORGULLO)) : 0);
            }
            Suceso causa = suceso.causadoPor() == 0 ? null : pueblo.sucesos.get(suceso.causadoPor());
            String culpable = causa == null ? culpa : causa.autor();
            if (quien.esFamilia(culpable) || causa != null && quien.persona.equals(culpable)) {
                siente(Emocion.VERGUENZA, fuerza * 0.4 * (1 + es(Rasgo.ORGULLO)) * (es(Rasgo.HONRADEZ) >= 0 ? 1 : 0.3));
            }
        } else {
            siente(Emocion.GRATITUD, fuerza * -dano * Math.max(0, cercania));
            siente(Emocion.DESCONFIANZA, dano == 0 ? 0 : fuerza * Math.max(0, -cercania) * 0.5);
        }
        if (quien.persona.equals(suceso.beneficia())) {
            siente(Emocion.GRATITUD, fuerza * (1 + bien - mal));
        }
        if (version.via() == Vivencia.Via.OIDO && Math.abs(dano) <= SE_PRESTA_A_RISA && cercania <= 0.4 && es(Rasgo.SOCIABLE) > 0.4) {
            siente(Emocion.DIVERSION, fuerza * es(Rasgo.SOCIABLE) * 0.6);
        }
    }

    // ---- Lo que cambia entre ellos ----

    private void opinar(double cansa) {
        double idea = quien.idea(culpa);
        double dano = hecho.dano();
        if (idea < -Conclusion.CLARA && dano < 0) {
            siente(Emocion.SORPRESA, fuerza * 0.9);
            siente(Emocion.DESCONFIANZA, fuerza * 0.7 * -idea / 100 + 6);
        }
        double pesa = idea < -Conclusion.CLARA && dano > 0 ? 1.2 : 1;
        double neto = bien - mal;
        double carino;
        if (leToco) {
            carino = hecho.aprecio() * version.seguro() / 100 * deSuModo(hecho.aprecio());
        } else {
            carino = (-dano * cercania * (version.via() == Vivencia.Via.OIDO ? 0.8 : 1.1) + 0.35 * neto
                    + (quien.persona.equals(suceso.beneficia()) ? 0.6 : 0)) * fuerza * DE_LEJOS;
        }
        carino *= pesa / cansa;
        double miedo = hecho.violento() ? emociones.getOrDefault(Emocion.MIEDO, 0.0) * DE_LEJOS : dano < 0 ? -5 : 0;
        quien.mover(culpa, new Lazo.Cambia(carino, carino * (carino < 0 ? 0.8 : 0.45), neto * fuerza * DE_LEJOS / cansa, miedo), pueblo.calendario);
        if (Math.abs(carino) > DICE_ALGO) {
            double nueva = Math.max(-100, Math.min(100, idea + carino * 0.9));
            quien.ideas.put(culpa, nueva);
            Conclusion concluye = Conclusion.de(idea, nueva, quien.conclusiones.get(culpa));
            if (concluye != null) {
                quien.conclusiones.put(culpa, concluye);
            }
        }
    }

    /** Quien es bueno perdona más, y quien es orgulloso menos. */
    private double deSuModo(double aprecio) {
        Caracter suyo = quien.caracter;
        return aprecio > 0 ? 0.6 + suyo.fuerza(Rasgo.BONDAD) * 0.4
                : 0.5 + suyo.fuerza(Rasgo.ORGULLO) * 0.4 + (2 - suyo.fuerza(Rasgo.BONDAD)) * 0.1;
    }

    // ---- Lo que recuerda ----

    private Vivencia antes(long ahora) {
        Vivencia antes = null;
        for (Vivencia una : quien.vivencias) {
            if (una.esLoMismo(hecho.id(), culpa, leToco ? null : suceso.victima(), version.via()) && ahora - una.cuando() < OTRA_VEZ * Calendario.DIA) {
                antes = una;
            }
        }
        return antes;
    }

    private Vivencia recordar(Vivencia antes, long ahora) {
        Emocion primera = mayor(null);
        double cuanto = primera == null ? 0 : emociones.get(primera);
        if (cuanto < Mente.SE_OLVIDA) {
            return null;
        }
        Emocion segunda = mayor(primera);
        if (segunda != null && (emociones.get(segunda) < 0.35 * cuanto || emociones.get(segunda) < Mente.SE_OLVIDA)) {
            segunda = null;
        }
        Vivencia nueva;
        if (antes == null) {
            nueva = new Vivencia(hecho.id(), suceso.numero(), culpa, leToco ? null : suceso.victima(), version.via(), primera, segunda,
                    Math.min(100, cuanto), ahora, 1);
        } else {
            double queda = Mente.intensidad(antes, ahora);
            nueva = antes.otraVez(suceso.numero(), Math.min(100, hecho.cansa() ? Math.max(queda, cuanto) : queda * 0.5 + cuanto), primera, segunda, ahora);
            quien.vivencias.remove(antes);
        }
        quien.vivencias.add(nueva);
        if (primera.esBuena()) {
            quien.estres = Math.max(0, quien.estres - cuanto * 0.6 * (leToco ? 1 : ALIVIA_LO_AJENO));
        } else {
            quien.estres = Math.min(Mente.ESTRES_MAXIMO, quien.estres + cuanto * (leToco ? 1 : DE_LEJOS) * (2 - quien.caracter.de(Rasgo.TEMPLE) * 0.012));
            quien.malDia |= cuanto >= Mente.SE_SIENTE;
        }
        return nueva;
    }

    /** La emoción más fuerte sin contar esa, o null. */
    private Emocion mayor(Emocion sin) {
        return emociones.entrySet().stream().filter(par -> par.getKey() != sin).max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }
}
