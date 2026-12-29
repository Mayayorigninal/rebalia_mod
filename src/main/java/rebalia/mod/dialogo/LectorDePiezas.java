package rebalia.mod.dialogo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import rebalia.mod.datos.Campos;
import rebalia.mod.datos.Nodo;
import rebalia.mod.datos.Parecidos;
import rebalia.mod.dialogo.condiciones.DeLaPlatica;
import rebalia.mod.dialogo.condiciones.Todas;

/** Lee un archivo de piezas/: una lista con una pieza por renglón. */
public final class LectorDePiezas {
    public static final String CARPETA = "piezas";
    /** Contesta a lo que el jugador escogió, y va con «a». */
    static final String CONTESTA = "r";
    /** Contesta a una acción del menú, y va con «a». */
    static final String A_UNA_ACCION = "a";
    /** De aquí sale lo que alguien hizo hoy, para llenar {hoy}. */
    static final String HOY = "hoy";
    /** Los que existen, y qué es cada uno. */
    public static final Map<String, String> MOMENTOS = Map.ofEntries(Map.entry("apertura", "el saludo"), Map.entry("hecho", "lo que sabe"),
            Map.entry("siento", "lo que siente"), Map.entry("pero", "lo otro que siente"), Map.entry("gancho", "te pregunta algo"),
            Map.entry(CONTESTA, "contesta a lo que dijiste"), Map.entry(A_UNA_ACCION, "contesta a una acción"), Map.entry("cierre", "se despide"),
            Map.entry("como_estas", "cómo está"), Map.entry("anhelo", "lo que quiere"), Map.entry("fe", "en qué cree"),
            Map.entry("concluye", "cambió de opinión sobre ti"), Map.entry("confia", "te cuenta un secreto"), Map.entry("opina", "qué opina de otro"),
            Map.entry("mania", "su manía"), Map.entry("lluvia", "cuando llueve"), Map.entry("chiste", "un chiste"), Map.entry(HOY, "algo que hizo hoy"),
            Map.entry("v_abre", "empieza un chisme con un vecino"), Map.entry("v_cuenta", "lo cuenta"), Map.entry("v_oye", "contesta al chisme"),
            Map.entry("v_cierra", "termina el chisme"), Map.entry("p_abre", "le habla a su hijo"), Map.entry("p_hijo", "contesta su hijo"),
            Map.entry("p_sigue", "sigue el padre o la madre"), Map.entry("p_fin", "termina su hijo"), Map.entry("tiene_pareja", "avisa que no está libre"), Map.entry("celos", "la pareja engañada"),
            Map.entry("se_separan", "terminó con su pareja"), Map.entry("familia_opone", "su familia no te acepta"),
            Map.entry("familia_cede", "su familia ya te acepta"), Map.entry("rival_amor", "también le quería"), Map.entry("fe_opone", "su fe no lo permite"),
            Map.entry("pueblo_murmura", "la gente habla"), Map.entry("tu_pareja_sabe", "tu pareja se enteró"),
            Map.entry("miedo_noche", "tu hijo tiene miedo"), Map.entry("orgullo", "tu hijo presume de ti"),
            Map.entry("publica", "escribe en la red social"), Map.entry("comenta", "comenta lo que publicaste"),
            Map.entry("responde", "comenta lo que publicó otro vecino"));
    static final Set<String> HUECOS = Textos.conLosDeLaMente("jugador", "npc", "victima", "cuento", "hoy", "otro");

    private final Campos campos;
    private final Menciones menciones = new Menciones();

    private LectorDePiezas(Campos campos) {
        this.campos = campos;
    }

    public static Piezas leer(String id, String archivo, Campos campos) {
        var lector = new LectorDePiezas(campos);
        Map<String, List<Pieza>> todas = new HashMap<>();
        Nodo lista = campos.nodo(CARPETA);
        if (lista == null || !lista.esLista()) {
            campos.error(campos.linea(), "un archivo de piezas/ lleva «piezas:» y debajo una lista, como «- {m: apertura, si: {trato: amigo}, t: [\"¡Qué gusto!\"]}»");
        } else {
            for (Nodo una : lista.lista()) {
                Pieza leida = lector.pieza(campos.de(una));
                if (leida != null) {
                    todas.computeIfAbsent(leida.momento(), nuevo -> new ArrayList<>()).add(leida);
                }
            }
        }
        return new Piezas(id, archivo, todas, lector.menciones);
    }

    private Pieza pieza(Campos una) {
        String momento = una.textoObligatorio("m");
        if (!momento.isEmpty() && !MOMENTOS.containsKey(momento)) {
            una.error(una.linea("m"), "no conozco el momento «" + momento + "»" + Parecidos.pista(momento, MOMENTOS.keySet()) + ". Puede ser: "
                    + String.join(", ", new TreeSet<>(MOMENTOS.keySet())));
        }
        List<Condicion> todas = new ArrayList<>();
        var lectura = new Lectura(una, menciones);
        Condicion si = lectura.condicion("si");
        if (si != Condicion.SIEMPRE) {
            todas.add(si);
        }
        // Van fuera de «si» porque casi todas las llevan.
        boolean contesta = momento.equals(CONTESTA) || momento.equals(A_UNA_ACCION);
        if (contesta && !una.tiene("a")) {
            una.error(una.linea(), "a esta pieza le falta «a», a qué contesta");
        }
        for (String campo : new String[] {"a", "voz"}) {
            if (una.tiene(campo)) {
                todas.add(DeLaPlatica.leer(campo, lectura));
            }
        }
        List<String> textos = textos(una, "t");
        if (textos.isEmpty()) {
            una.error(una.linea(), "a esta pieza le falta «t», la lista de lo que dice");
        }
        List<String> femenino = textos(una, "f");
        boolean unica = una.siNo("unica", false);
        String codigo = una.texto("c", "");
        una.cerrar();
        Condicion junta = todas.isEmpty() ? Condicion.SIEMPRE : todas.size() == 1 ? todas.getFirst() : new Todas(List.copyOf(todas));
        return new Pieza(new Origen(una.archivo(), momento, codigo), momento, junta, textos, femenino, unica, DeLaPlatica.esDeTodos(junta), una.linea());
    }

    private List<String> textos(Campos una, String campo) {
        List<String> todos = una.textos(campo);
        for (String texto : todos) {
            if (texto.isBlank()) {
                una.error(una.linea(campo), "aquí hay una frase vacía");
            }
            // {Hoy} es lo mismo que {hoy}: la mayúscula se pone sola al empezar una frase.
            Textos.revisar(Textos.enMinusculas(texto), una.linea(campo), una, menciones, HUECOS);
        }
        return todos.stream().map(Textos::enMinusculas).toList();
    }
}
