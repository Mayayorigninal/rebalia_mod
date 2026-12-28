package rebalia.mod.mente;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import rebalia.mod.datos.Semilla;

/**
 * La gente de un pueblo: sus mentes y lo que se cuenta entre ellos. La fama de un jugador es de cada comunidad, porque está
 * hecha de lo que su gente vio u oyó. No usa nada de Minecraft.
 */
public final class Comunidad {
    /** Días en que una noticia sigue siendo tema. */
    private static final int ES_TEMA = 6;
    /** De cada plática en que cabe un chisme, en cuántas sale. Más, y todo el pueblo sabe todo al día siguiente. */
    private static final double SALE_EL_TEMA = 0.3;
    /** Al oír un chisme se siente esta parte de lo que sentiría quien lo vivió. */
    private static final double DE_OIDAS = 0.35;

    final Map<String, Mente> mentes = new TreeMap<>();
    /** Quién ocupa ahora cada id: 0 es la primera persona. */
    final Map<String, Integer> relevos = new HashMap<>();
    /** Cómo se llama cada persona de la que alguien habla, aunque ya no esté. */
    final Map<String, Quien> nombres = new HashMap<>();
    final List<Noticia> noticias = new ArrayList<>();
    final Calendario calendario;
    final Random azar;
    int numeros;
    /** El último día en que alguien murió de tristeza, en ticks del pueblo. */
    long ultimaPena = -Calendario.DIA * 1000;
    /** Quienes murieron y podrían volver. Mientras tanto ni sienten ni platican. */
    private final Set<String> ausentes = new HashSet<>();
    private Map<String, Hecho> hechos = Map.of();

    public Comunidad(Calendario calendario, Random azar) {
        this.calendario = calendario;
        this.azar = azar;
    }

    public void usar(Map<String, Hecho> nuevos) {
        hechos = nuevos;
    }

    public Map<String, Hecho> hechos() {
        return hechos;
    }

    public Calendario calendario() {
        return calendario;
    }

    public Collection<Mente> mentes() {
        return Collections.unmodifiableCollection(mentes.values());
    }

    /** La mente de quien ocupa ahora ese id, o null si no tiene. */
    public Mente de(String id) {
        return mentes.get(personaDe(id));
    }

    /** Si vive aquí, y vive. */
    public boolean esta(String persona) {
        return mentes.containsKey(persona) && !ausentes.contains(persona);
    }

    public void falta(String persona, boolean falta) {
        if (falta) {
            ausentes.add(persona);
        } else {
            ausentes.remove(persona);
        }
    }

    /** Quién ocupa ahora ese id. */
    public String personaDe(String id) {
        return Personas.npc(id, relevos.getOrDefault(id, 0));
    }

    public Quien quien(String persona) {
        return nombres.getOrDefault(persona, Quien.ALGUIEN);
    }

    /** Se acuerda de cómo se llama, por si después alguien habla de esa persona. */
    public void conocer(String persona, String nombre, boolean mujer) {
        nombres.put(persona, new Quien(nombre, mujer));
    }

    // ---- Quién llega y quién falta ----

    /** Alguien que no estaba. */
    public Mente llega(String id, String nombre, boolean mujer, Caracter caracter, Map<String, Lazo> escritos) {
        String persona = personaDe(id);
        Mente nueva = new Mente(persona, caracter);
        mentes.put(persona, nueva);
        conocer(persona, nombre, mujer);
        nueva.lazos.putAll(escritos);
        for (Necesidad cual : Necesidad.values()) {
            nueva.satisfecha.put(cual, calendario.ahora() - (long) (azar.nextDouble() * 3 * Calendario.DIA));
        }
        return nueva;
    }

    /** Lo que su archivo dice ahora: su nombre, cómo es y a quién quiere. Lo escrito manda; lo que ya vivió con otros no se toca. */
    public void alDia(String id, Quien quien, Alma alma) {
        Mente suya = de(id);
        nombres.put(suya.persona, quien);
        suya.caracter = suya.caracter.con(alma.caracter(), alma.importa());
        alma.lazos().forEach((otro, lazo) -> {
            String persona = personaDe(otro);
            suya.lazos.merge(persona, new Lazo(lazo.aprecio(), lazo.trato(), lazo.es(), calendario.ahora()),
                    (antes, escrito) -> new Lazo(antes.aprecio(), antes.trato(), escrito.es(), antes.cuando()));
            Mente otra = mentes.get(persona);
            if (otra != null) {
                Parentesco es = lazo.es() == null ? null : lazo.es().inverso();
                otra.lazos.merge(suya.persona, new Lazo(lazo.aprecio(), 0, es, calendario.ahora()),
                        (antes, nuevo) -> antes.esFamilia() || es == null ? antes : new Lazo(antes.aprecio(), antes.trato(), es, antes.cuando()));
            }
        });
    }

    /** Otra persona ocupará ese lugar. Quien estaba sigue en la memoria de los demás. */
    public void releva(String id) {
        falta(personaDe(id), false);
        mentes.remove(personaDe(id));
        relevos.merge(id, 1, Integer::sum);
    }

    /** Su archivo ya no existe. */
    public void retirar(String id) {
        mentes.remove(personaDe(id));
    }

    // ---- Lo que pasa ----

    /**
     * Pasó algo.
     *
     * @param quien    quién lo causó, o null
     * @param victima  a quién le pasó
     * @param testigos quiénes lo vieron, sin contar a la víctima
     */
    public void paso(String cual, String quien, String victima, Collection<String> testigos) {
        Hecho hecho = hechos.get(cual);
        if (hecho == null) {
            return;
        }
        Mente suya = victima == null ? null : mentes.get(victima);
        if (suya != null) {
            suya.sentir(hecho, quien, null, Vivencia.Via.VIVIDO, 1, calendario, azar);
            suya.ordenar(hechos, calendario);
        }
        Noticia noticia = null;
        if (hecho.esChisme()) {
            noticia = new Noticia(++numeros, cual, quien, victima, calendario.ahora());
            noticias.add(noticia);
            if (suya != null) {
                suya.noticias.put(noticia.numero(), "");
            }
        }
        for (String testigo : testigos) {
            Mente otra = mentes.get(testigo);
            if (otra == null || ausentes.contains(testigo) || testigo.equals(quien) || testigo.equals(victima)) {
                continue;
            }
            if (noticia != null) {
                otra.noticias.put(noticia.numero(), "");
            }
            double factor = segun(hecho, otra, victima, hecho.testigos());
            if (factor > 0) {
                otra.sentir(hecho, quien, victima, Vivencia.Via.VISTO, factor, calendario, azar);
                otra.ordenar(hechos, calendario);
            }
        }
    }

    /** Cuánto le llega algo que le pasó a otro. Más si lo quiere; si no lo soporta, casi nada. */
    private double segun(Hecho hecho, Mente quien, String victima, double base) {
        double aprecio = victima == null ? 0 : quien.aprecio(victima, calendario);
        return hecho.segunCarino() ? Math.max(0.05, aprecio / 100) * Math.max(base, 0.5) * 2 : base * Math.max(0, 1 + aprecio / 70);
    }

    /** Todos se enteran el mismo día, como de una muerte. */
    public void seEnteranTodos(String cual, String quien, String victima) {
        paso(cual, quien, victima, List.copyOf(mentes.keySet()));
    }

    // ---- Verse ----

    /** Los que están juntos platican por parejas, más con quien más quieren. */
    public void encuentro(List<String> juntos) {
        List<Mente> libres = new ArrayList<>(juntos.stream().filter(this::esta).map(mentes::get).toList());
        Collections.shuffle(libres, azar);
        while (libres.size() > 1) {
            Mente una = libres.removeLast();
            Mente mejor = null;
            double mayor = Double.NEGATIVE_INFINITY;
            for (Mente otra : libres) {
                double gusto = una.aprecio(otra.persona, calendario) + azar.nextGaussian() * 25;
                if (gusto > mayor) {
                    mayor = gusto;
                    mejor = otra;
                }
            }
            libres.remove(mejor);
            double ganas = (una.caracter.de(Rasgo.SOCIABLE) + mejor.caracter.de(Rasgo.SOCIABLE)) / 200.0;
            if (mayor > -45 && azar.nextDouble() < ganas) {
                platicar(una, mejor);
            }
        }
    }

    /** Dos de aquí se hablan. Casi siempre se caen un poco mejor; a veces terminan en pleito. */
    public Resultado.Platica platicar(String una, String otra) {
        return esta(una) && esta(otra) && !una.equals(otra) ? platicar(mentes.get(una), mentes.get(otra)) : new Resultado.Platica(Resultado.NORMAL, null);
    }

    private Resultado.Platica platicar(Mente a, Mente b) {
        double afin = afinidad(a, b);
        double tension = Math.max(0, -a.aprecio(b.persona, calendario)) / 100 + (a.estres + b.estres) / 4000;
        double pleito = (0.003 + Math.max(0, -afin) * 0.03 + tension * 0.04) * (a.caracter.fuerza(Rasgo.GENIO) + b.caracter.fuerza(Rasgo.GENIO)) / 2;
        for (int turno = 0; turno < 2; turno++) {
            Mente uno = turno == 0 ? a : b;
            Mente otro = turno == 0 ? b : a;
            uno.lazos.put(otro.persona, uno.lazos.getOrDefault(otro.persona,
                    new Lazo(primeraImpresion(afin), 0, null, calendario.ahora())).platicaron());
            uno.querer(otro.persona, afin * 1.6, calendario);
            uno.satisfacer(Necesidad.COMPANIA, calendario);
            if (uno.lazos.get(otro.persona).esFamilia()) {
                uno.satisfacer(Necesidad.FAMILIA, calendario);
            }
        }
        if (azar.nextDouble() < pleito) {
            paso("pleito", a.persona, b.persona, List.of());
            a.sentir(hechos.getOrDefault("pleito", NADA), b.persona, null, Vivencia.Via.VIVIDO, 0.8, calendario, azar);
            return new Resultado.Platica(Resultado.PLEITO, null);
        }
        Resultado como = Resultado.NORMAL;
        if (azar.nextDouble() < 0.05 * a.caracter.fuerza(Rasgo.BONDAD) * (1 + afin)) {
            paso("ayuda", a.persona, b.persona, List.of());
        } else if (azar.nextDouble() < 0.10 * (1 + afin)) {
            paso("buen_rato", a.persona, b.persona, List.of());
            paso("buen_rato", b.persona, a.persona, List.of());
            como = Resultado.BUEN_RATO;
        }
        consolar(b, a);
        como = consolar(a, b) ? Resultado.CONSUELO : como;
        contar(b, a);
        Noticia contada = contar(a, b);
        return contada == null ? new Resultado.Platica(como, null) : new Resultado.Platica(Resultado.CHISME, new Interior(this, a, b.persona).decir(contada));
    }

    /** Por si a alguien se le ocurre borrar un hecho que el mod usa. */
    private static final Hecho NADA = new Hecho("", 0, 0, List.of(), 0, 1, 0, false, Set.of(), false, 0, new Hecho.Relato("", "", "", ""));

    /** Quien quiere a alguien que está mal, lo anima. */
    private boolean consolar(Mente quien, Mente aQuien) {
        if (aQuien.estres > 250 && quien.aprecio(aQuien.persona, calendario) >= Aprecio.SIMPATIA.desde()
                && azar.nextDouble() < quien.caracter.fuerza(Rasgo.BONDAD) * 0.5) {
            paso("consuelo", quien.persona, aQuien.persona, List.of());
            aQuien.estres = Math.max(0, aQuien.estres - 60);
            aQuien.enCrisis = 0;
            return true;
        }
        return false;
    }

    private static double primeraImpresion(double afin) {
        return 6 + afin * 10;
    }

    /** Qué tanto congenian esos dos, de -1.2 a 1.5. Siempre es igual para la misma pareja, y casi siempre algo bueno. */
    double afinidad(Mente a, Mente b) {
        boolean orden = a.persona.compareTo(b.persona) < 0;
        double base = Semilla.azar(orden ? a.persona + "+" + b.persona : b.persona + "+" + a.persona, 41).nextGaussian() * 0.45 + 0.3;
        if (a.caracter.alto(Rasgo.GENIO) && b.caracter.alto(Rasgo.GENIO)) {
            base -= 0.5;
        }
        if (a.caracter.alto(Rasgo.ORGULLO) && b.caracter.alto(Rasgo.ORGULLO)) {
            base -= 0.3;
        }
        base += (a.caracter.de(Rasgo.BONDAD) + b.caracter.de(Rasgo.BONDAD) - 100) / 250.0;
        for (Importa que : a.caracter.importa()) {
            base += b.caracter.leImporta(que) ? 0.25 : 0;
        }
        return Math.max(-1.2, Math.min(1.5, base));
    }

    // ---- Chismes ----

    /** Le cuenta la noticia más interesante que el otro no sepa, o devuelve null. */
    private Noticia contar(Mente quien, Mente aQuien) {
        Noticia mejor = null;
        for (Noticia una : noticias) {
            if (quien.noticias.containsKey(una.numero()) && !aQuien.noticias.containsKey(una.numero())
                    && !aQuien.persona.equals(una.quien()) && !quien.persona.equals(una.quien()) && (mejor == null || interesa(una) > interesa(mejor))) {
                mejor = una;
            }
        }
        double ganas = mejor == null ? 0 : interesa(mejor) * quien.caracter.fuerza(Rasgo.SOCIABLE) * SALE_EL_TEMA;
        // Quien solo lo oyó, y no lo vio, lo repite menos.
        if (azar.nextDouble() < (mejor != null && quien.noticias.get(mejor.numero()).isEmpty() ? ganas : ganas / 2)) {
            oir(aQuien, mejor, quien.persona);
            return mejor;
        }
        return null;
    }

    private double interesa(Noticia una) {
        Hecho hecho = hechos.get(una.hecho());
        double viejo = (double) (calendario.ahora() - una.cuando()) / Calendario.DIA / ES_TEMA;
        return hecho == null || viejo > 1 ? 0 : hecho.seCuenta() * (1 - viejo * 0.7);
    }

    private void oir(Mente quien, Noticia una, String deQuien) {
        quien.noticias.put(una.numero(), deQuien);
        Hecho hecho = hechos.get(una.hecho());
        double factor = una.victima() != null && una.victima().equals(quien.persona) ? 0 : segun(hecho, quien, una.victima(), DE_OIDAS);
        if (factor > 0) {
            quien.sentir(hecho, una.quien(), una.victima(), Vivencia.Via.OIDO, factor, calendario, azar);
        }
    }

    /** Un chisme que ese NPC sabe y todavía no le cuenta a ese jugador, o null. No le cuenta lo que él mismo hizo. */
    public Noticia paraContar(Mente quien, String jugador) {
        return noticias.stream().filter(una -> interesa(una) > 0 && quien.noticias.containsKey(una.numero())
                && !jugador.equals(una.quien()) && !jugador.equals(una.victima()) && !quien.persona.equals(una.quien())
                && !quien.contadas.contains(una.numero() + jugador)).max((a, b) -> Double.compare(interesa(a), interesa(b))).orElse(null);
    }

    /** Ya se lo contó. */
    public void contada(Mente quien, Noticia una, String jugador) {
        quien.contadas.add(una.numero() + jugador);
    }

    // ---- Cada día ----

    /** Lo que pasa una vez por día del pueblo. */
    public void amanece() {
        noticias.removeIf(una -> calendario.ahora() - una.cuando() > ES_TEMA * Calendario.DIA);
        Set<Integer> quedan = new HashSet<>();
        noticias.forEach(una -> quedan.add(una.numero()));
        for (Mente una : mentes.values()) {
            if (ausentes.contains(una.persona)) {
                continue;
            }
            una.noticias.keySet().retainAll(quedan);
            una.contadas.removeIf(cual -> !quedan.contains(Integer.parseInt(cual.substring(0, cual.indexOf('@')))));
            double descanso = 8 + una.caracter.de(Rasgo.TEMPLE) * 0.2;
            una.estres = Math.max(0, una.estres - (una.malDia ? descanso / 2 : descanso) - una.estres * 0.04);
            una.malDia = false;
            una.enCrisis = una.estaEnCrisis() ? una.enCrisis + 1 : 0;
            if (una.nivel(Necesidad.COMPANIA, calendario) < 20) {
                paso("soledad", null, una.persona, List.of());
            } else if (una.estres < 100 && azar.nextDouble() < 0.12) {
                paso("buen_dia", null, una.persona, List.of());
            }
            una.ordenar(hechos, calendario);
        }
        olvidarNombres();
    }

    /** Nombres de quienes ya nadie recuerda. */
    private void olvidarNombres() {
        Set<String> usados = new HashSet<>(mentes.keySet());
        for (Mente una : mentes.values()) {
            una.lazos.forEach((otra, lazo) -> usados.add(otra));
            una.vivencias.forEach(cosa -> {
                usados.add(cosa.quien());
                usados.add(cosa.victima());
            });
        }
        noticias.forEach(una -> {
            usados.add(una.quien());
            usados.add(una.victima());
        });
        nombres.keySet().retainAll(usados);
    }

    /** Un paisaje de quiénes son amigos y quiénes no, para revisar que el pueblo se vea vivo. */
    public long lazosDe(Mente una, Aprecio cual) {
        return una.lazos.keySet().stream().filter(otra -> !Personas.esJugador(otra) && mentes.containsKey(otra)
                && cual.incluye(Aprecio.de(una.aprecio(otra, calendario)))).count();
    }
}
