package rebalia.mod.mente;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * La gente de un pueblo: sus mentes y lo que de verdad ha pasado. Cómo platican está en {@link Platicas} y qué se cuentan, en
 * {@link Chismes}. La fama de un jugador es de cada comunidad, porque está
 * hecha de lo que su gente vio u oyó. No usa nada de Minecraft.
 */
public final class Comunidad {
    /** Días sin verse, en ticks, para olvidar lo que se platicó con alguien que ni se conoce. */
    private static final long SE_OLVIDA_UNA_CARA = 30 * Calendario.DIA;
    final Map<String, Mente> mentes = new TreeMap<>();
    /** Quién ocupa ahora cada id: 0 es la primera persona. */
    final Map<String, Integer> relevos = new HashMap<>();
    /** Cómo se llama cada persona de la que alguien habla, aunque ya no esté. */
    final Map<String, Quien> nombres = new HashMap<>();
    /** Lo que de verdad pasó y alguien todavía sabe, por su número. */
    final Map<Integer, Suceso> sucesos = new TreeMap<>();
    final Calendario calendario;
    final Random azar;
    int numeros;
    /** Quién dijo ya cada frase que en un pueblo solo dice una persona, por el número de la frase. */
    final Map<Integer, String> unicas = new TreeMap<>();
    /** El último día en que alguien murió de tristeza, en ticks del pueblo. */
    long ultimaPena = -Calendario.DIA * 1000;
    /** Quienes murieron y podrían volver. Mientras tanto ni sienten ni platican. */
    private final Set<String> ausentes = new HashSet<>();
    private final Platicas platicas = new Platicas(this);
    private final Chismes chismes = new Chismes(this);
    private final Voluntad voluntad = new Voluntad(this);
    private final Amores amores = new Amores(this);
    private Costumbres costumbres = Costumbres.NINGUNA;
    private Limites limites = Limites.NORMALES;
    private Function<String, Collection<String>> mirones = quien -> List.of();

    public Comunidad(Calendario calendario, Random azar) {
        this.calendario = calendario;
        this.azar = azar;
    }

    public void usar(Costumbres nuevas) {
        costumbres = nuevas;
    }

    public void limitar(Limites nuevos) {
        limites = nuevos;
    }

    Limites limites() {
        return limites;
    }

    /** @param cuales quiénes están viendo a alguien en este momento */
    public void ver(Function<String, Collection<String>> cuales) {
        mirones = cuales;
    }

    Collection<String> mirones(String persona) {
        return mirones.apply(persona);
    }

    public Voluntad voluntad() {
        return voluntad;
    }

    void pelearse(Mente una, Mente otra) {
        platicas.pelearse(una, otra);
    }

    Amores amores() {
        return amores;
    }

    public Costumbres costumbres() {
        return costumbres;
    }

    public Map<String, Hecho> hechos() {
        return costumbres.hechos();
    }

    Chismes chismes() {
        return chismes;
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

    /** Si alguien que existió ya no está, o si otra persona ocupa su lugar. De un jugador, nunca: siempre vuelve. */
    public boolean murio(String persona) {
        return !Personas.esJugador(persona) && (ausentes.contains(persona) || !persona.equals(personaDe(Personas.id(persona))));
    }

    public Quien quien(String persona) {
        return nombres.getOrDefault(persona, Quien.ALGUIEN);
    }

    /** Se acuerda de cómo se llama, por si después alguien habla de esa persona. */
    public void conocer(String persona, String nombre, boolean mujer) {
        nombres.put(persona, new Quien(nombre, mujer));
    }

    /** Si esa persona puede decir algo que en el pueblo solo dice una. */
    public boolean leToca(String frase, String persona) {
        String quien = unicas.get(frase.hashCode());
        return quien == null || quien.equals(persona) || !mentes.containsKey(quien);
    }

    public void esDe(String frase, String persona) {
        unicas.put(frase.hashCode(), persona);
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

    /**
     * Lo que su archivo dice ahora: su nombre, cómo es y a quién quiere. Lo escrito manda; lo que ya vivió con otros no se
     * toca. Al terminar con todos hay que llamar a {@link #pertenecer}.
     */
    public void alDia(String id, Quien quien, Alma alma, boolean autoridad, boolean adulto, boolean mortal) {
        Mente suya = de(id);
        nombres.put(suya.persona, quien);
        suya.propio = suya.propio.con(alma.caracter(), alma.valores());
        suya.autoridad = autoridad;
        suya.adulto = adulto;
        suya.mortal = mortal;
        alma.lazos().forEach((otro, lazo) -> {
            String persona = personaDe(otro);
            suya.lazos.merge(persona, Lazo.nuevo(lazo.carino(), lazo.es(), calendario.ahora()), (antes, escrito) -> suya.separados.contains(persona) ? antes : antes.con(escrito.es()));
            Mente otra = mentes.get(persona);
            if (otra != null) {
                Parentesco es = lazo.es() == null ? null : lazo.es().inverso();
                otra.lazos.merge(suya.persona, Lazo.nuevo(lazo.carino(), es, calendario.ahora()),
                        (antes, nuevo) -> antes.esFamilia() || es == null || otra.separados.contains(suya.persona) ? antes : antes.con(es));
            }
        });
    }

    /** Le suma a cada quien lo que le toca por su familia y su fe. */
    public void pertenecer(Map<String, Alma> almas) {
        Pertenencia.repartir(mentes, almas, costumbres);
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
     * Pasó algo a la vista.
     *
     * @param quien    quién lo causó, o null
     * @param victima  a quién le pasó
     * @param testigos quiénes lo vieron, sin contar a la víctima
     */
    public void paso(String cual, String quien, String victima, Collection<String> testigos) {
        paso(new Suceso(0, cual, quien, victima, null, 0, null, calendario.ahora()), quien, testigos);
    }

    /** Lo mismo, sin que nadie viera quién fue. La víctima puede sospechar de quien no es. */
    public void aEscondidas(String cual, String quien, String victima) {
        Mente suya = mentes.get(victima);
        String sospecha = suya == null ? null : chismes.sospechoso(suya);
        paso(new Suceso(0, cual, quien, victima, null, 0, null, calendario.ahora()), sospecha, List.of());
    }

    /**
     * @param que   lo que de verdad pasó, todavía sin número
     * @param culpa a quién culpa la víctima, o null si no sabe
     */
    void paso(Suceso que, String culpa, Collection<String> testigos) {
        Hecho hecho = hechos().get(que.acto());
        if (hecho == null) {
            return;
        }
        Suceso suceso = que;
        if (hecho.esChisme()) {
            suceso = new Suceso(++numeros, que.acto(), que.autor(), que.victima(), que.beneficia(), que.causadoPor(), que.lugar(), que.cuando());
            sucesos.put(numeros, suceso);
        }
        String victima = suceso.victima();
        Mente suya = victima == null ? null : mentes.get(victima);
        if (suya != null) {
            // Quien solo sospecha no lo vio: con eso no se castiga a nadie.
            boolean loVio = culpa == null || culpa.equals(suceso.autor());
            enterarse(suya, hecho, suceso, new Version(suceso.numero(), culpa, 1, Vivencia.Via.VIVIDO, null, loVio ? 100 : Chismes.SOSPECHA, 0,
                    calendario.ahora()));
        }
        for (String testigo : testigos) {
            Mente otra = mentes.get(testigo);
            if (otra != null && !ausentes.contains(testigo) && !testigo.equals(suceso.autor()) && !testigo.equals(victima)) {
                enterarse(otra, hecho, suceso, Version.propia(suceso.numero(), suceso.autor(), Vivencia.Via.VISTO, calendario.ahora()));
            }
        }
    }

    /** Lo sabe, y lo siente si lo cree. */
    void enterarse(Mente quien, Hecho hecho, Suceso suceso, Version version) {
        if (suceso.numero() > 0) {
            quien.versiones.put(suceso.numero(), version);
        }
        if (version.laCree()) {
            Sentir.de(this, quien, hecho, suceso, version);
            quien.ordenar(hechos(), calendario);
            if (suceso.acto().equals(Amores.AMORIO)) {
                amores.seEntera(quien, suceso, version);
            }
        }
    }

    /** Cómo se le dice a alguien lo que le hizo a esa persona, tal como fue: «Le pegaste a Marta». Null si no es de contarse. */
    public String loQueHizo(String cual, String victima) {
        Hecho hecho = hechos().get(cual);
        String texto = hecho == null ? "" : Hecho.Relato.en(hecho.relato().loQueHiciste(), 1);
        // Si su archivo no lo dice, lo que hay ahí es cómo lo cuenta otro.
        return !texto.contains("{victima}") || texto.contains("{quien}") ? null
                : Character.toUpperCase(texto.charAt(0)) + texto.substring(1).replace("{victima}", quien(victima).primero());
    }

    /** Todos se enteran el mismo día, como de una muerte. */
    public void seEnteranTodos(String cual, String quien, String victima) {
        paso(cual, quien, victima, List.copyOf(mentes.keySet()));
    }

    // ---- Verse ----

    /** Los que están juntos platican por parejas, más con quien más quieren. */
    public void encuentro(List<String> juntos) {
        platicas.encuentro(juntos);
    }

    /** Dos de aquí se hablan. Casi siempre se caen un poco mejor; a veces terminan en pleito. */
    public Resultado.Platica platicar(String una, String otra) {
        return esta(una) && esta(otra) && !una.equals(otra) ? platicas.platicar(mentes.get(una), mentes.get(otra))
                : Resultado.Platica.cualquiera();
    }

    // ---- Cada día ----

    /**
     * Lo que pasa una vez por día del pueblo.
     *
     * @return quién murió de tristeza, o null, que es lo de casi siempre
     */
    public String amanece() {
        Set<Integer> quedan = new HashSet<>();
        for (Mente una : mentes.values()) {
            una.ordenarVersiones(sucesos, hechos(), calendario.ahora());
            quedan.addAll(una.versiones.keySet());
        }
        sucesos.keySet().retainAll(quedan);
        for (Mente una : mentes.values()) {
            una.dicho.keySet().removeIf(otra -> !una.lazos.containsKey(otra) && calendario.de(otra) - una.dicho.get(otra).cuando > SE_OLVIDA_UNA_CARA);
            una.contadas.removeIf(cual -> !quedan.contains(Integer.parseInt(cual.substring(0, cual.indexOf('@')))));
            if (ausentes.contains(una.persona)) {
                continue;
            }
            double descanso = 8 + una.caracter.de(Rasgo.TEMPLE) * 0.2;
            una.estres = Math.max(0, una.estres - (una.malDia ? descanso / 2 : descanso) - una.estres * 0.04);
            una.malDia = false;
            una.enCrisis = una.estaEnCrisis() ? una.enCrisis + 1 : 0;
            if (una.nivel(Necesidad.COMPANIA, calendario) < 20) {
                paso("soledad", null, una.persona, List.of());
            } else if (una.estres < 100 && azar.nextDouble() < 0.12) {
                paso("buen_dia", null, una.persona, List.of());
            }
            una.ordenar(hechos(), calendario);
        }
        for (Mente una : mentes.values()) {
            amores.amanece(una);
        }
        voluntad.amanece();
        olvidarNombres();
        return muereDePena();
    }

    private String muereDePena() {
        if (limites.pena() <= 0 || calendario.ahora() - ultimaPena < limites.entrePenas() * Calendario.DIA) {
            return null;
        }
        for (Mente una : mentes.values()) {
            if (una.mortal && una.adulto && !ausentes.contains(una.persona) && una.enCrisis >= limites.aguanta() && azar.nextDouble() < limites.pena()) {
                ultimaPena = calendario.ahora();
                return una.persona;
            }
        }
        return null;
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
            una.versiones.values().forEach(version -> usados.add(version.culpa()));
        }
        for (Suceso uno : sucesos.values()) {
            usados.add(uno.autor());
            usados.add(uno.victima());
        }
        nombres.keySet().retainAll(usados);
    }

    /** Un paisaje de quiénes son amigos y quiénes no, para revisar que el pueblo se vea vivo. */
    public long lazosDe(Mente una, Aprecio cual) {
        return una.lazos.keySet().stream().filter(otra -> !Personas.esJugador(otra) && mentes.containsKey(otra)
                && cual.incluye(Aprecio.de(una.aprecio(otra, calendario)))).count();
    }
}
