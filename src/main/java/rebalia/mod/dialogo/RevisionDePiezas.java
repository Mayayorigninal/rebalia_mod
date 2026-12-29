package rebalia.mod.dialogo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.MatchResult;
import rebalia.mod.datos.Problema;
import rebalia.mod.datos.Reglas;
import rebalia.mod.dialogo.condiciones.DeLaPlatica;
import rebalia.mod.dialogo.condiciones.Todas;
import rebalia.mod.mente.AccionDelMenu;
import rebalia.mod.mente.Voz;

/**
 * Comprueba que nadie se quede sin nada que decir: que en cada situación haya al menos una frase que diría cualquiera, y que
 * cada forma de hablar tenga de dónde escoger.
 */
public final class RevisionDePiezas {
    /** Con menos saludos que esto, se repiten en la semana. */
    private static final int VARIEDAD = 10;
    /** Los huecos que siempre se llenan en ese momento, además de estos. */
    private static final Set<String> SIEMPRE = Set.of("jugador", "npc", "o", "emocion", "animo", "caracter", "le_importa");
    private static final Map<String, Set<String>> SEGUROS = Map.of("hecho", Set.of("cuento"), "fe", Set.of("su_fe"), "anhelo", Set.of("quiero"),
            "opina", Set.of("otro"), "v_cuenta", Set.of("chisme"), "confia", Set.of("quiero"));

    private final Piezas piezas;
    private final List<Problema> problemas = new ArrayList<>();

    private RevisionDePiezas(Piezas piezas) {
        this.piezas = piezas;
    }

    public static List<Problema> avisos(Reglas reglas) {
        var revision = new RevisionDePiezas(reglas.piezas());
        revision.cobertura(reglas.costumbres().acciones().keySet());
        revision.variedad();
        reglas.archivosDePiezas().values().forEach(revision::repetidas);
        return revision.problemas;
    }

    private void cobertura(Set<String> acciones) {
        cadaUno("apertura", Map.of(), "trato");
        cadaUno("cierre", Map.of(), "trato");
        cadaUno("gancho", Map.of("fue", "malo"), "trato");
        cadaUno("gancho", Map.of("fue", "bueno"), "trato");
        for (String fue : DeLaPlatica.validos("fue")) {
            for (String via : DeLaPlatica.validos("via")) {
                cadaUno("hecho", Map.of("fue", fue, "via", via), "rol");
            }
        }
        cadaUno("siento", Map.of(), "emo");
        cadaUno("pero", Map.of(), "emo2");
        cadaUno("concluye", Map.of(), "idea");
        cadaUno("como_estas", Map.of(), "animo");
        cadaUno("fe", Map.of(), "devocion");
        cadaUno("opina", Map.of(), "le_cae");
        for (String animo : DeLaPlatica.validos("animo")) {
            cadaUno("hoy", Map.of("animo", animo), "faena");
        }
        for (String momento : List.of("anhelo", "chiste", "lluvia", "confia", "v_abre", "v_cuenta", "v_cierra", "p_hijo", "p_fin")) {
            hay(momento, Map.of());
        }
        cadaUno("publica", Map.of(), "animo");
        cadaUno("responde", Map.of(), "trato");
        for (String trae : DeLaPlatica.validos("trae")) {
            cadaUno("comenta", Map.of("trae", trae), "trato");
        }
        cadaUno("v_oye", Map.of(), "cree");
        cadaUno("p_abre", Map.of(), "soy");
        cadaUno("p_sigue", Map.of(), "soy");
        Map<String, List<String>> fines = new HashMap<>(Map.of("disculpa", List.of("acepta", "duda", "rechaza"),
                "justifica", List.of("acepta", "rechaza"), "niega", List.of("cree", "descubierto")));
        fines.forEach((a, suyos) -> suyos.forEach(fin -> hay("r", Map.of("a", a, "fin", fin))));
        List.of("pregunta_por", "por_mi", "por_el", "gracias").forEach(a -> hay("r", Map.of("a", a)));
        for (String accion : acciones) {
            AccionDelMenu.Fin.nombres().forEach(fin -> hay("a", Map.of("a", accion, "fin", fin)));
        }
    }

    private void cadaUno(String momento, Map<String, String> fijo, String campo) {
        for (String valor : DeLaPlatica.validos(campo)) {
            Map<String, String> caso = new HashMap<>(fijo);
            caso.put(campo, valor);
            hay(momento, caso);
        }
    }

    private void hay(String momento, Map<String, String> caso) {
        Set<String> seguros = new HashSet<>(SIEMPRE);
        seguros.addAll(SEGUROS.getOrDefault(momento, Set.of()));
        boolean hay = piezas.de(momento).stream().filter(Pieza::deTodos).filter(una -> !una.unica() && vale(una.si(), caso))
                .flatMap(una -> una.textos().stream()).anyMatch(texto -> seguros.containsAll(huecos(texto)));
        if (!hay) {
            problemas.add(new Problema(LectorDePiezas.CARPETA, 0, "falta una frase que pueda decir cualquiera: «m: " + momento + "»"
                    + (caso.isEmpty() ? "" : " con " + caso) + ". No debe pedir «voz» ni «fe», ni llevar un hueco que a veces no se llena. Agrégala en piezas/todos.yml", false));
        }
    }

    private static List<String> huecos(String texto) {
        return Textos.HUECO.matcher(texto).results().map((MatchResult uno) -> uno.group(1)).toList();
    }

    /** Lo que depende de otra cosa, como la hora, no se puede dar por seguro. */
    private static boolean vale(Condicion si, Map<String, String> caso) {
        return si == Condicion.SIEMPRE || si instanceof Todas varias && varias.condiciones().stream().allMatch(una -> vale(una, caso))
                || si instanceof DeLaPlatica una && caso.containsKey(una.campo()) && una.valores().contains(caso.get(una.campo()));
    }

    private void variedad() {
        for (Voz voz : Voz.values()) {
            for (Map<String, String> caso : List.of(Map.of("trato", "conocido"), Map.of("animo", "normal"))) {
                Map<String, String> suyo = new HashMap<>(caso);
                suyo.put("voz", voz.nombre());
                String momento = caso.containsKey("trato") ? "apertura" : "como_estas";
                long cuantas = piezas.de(momento).stream().filter(una -> vale(una.si(), suyo)).mapToLong(una -> una.textos().size()).sum();
                if (cuantas < VARIEDAD) {
                    problemas.add(new Problema(LectorDePiezas.CARPETA, 0, "quien habla con voz «" + voz.nombre() + "» solo tiene " + cuantas + " frases para «m: "
                            + momento + "», y se va a repetir. Escribe al menos " + VARIEDAD, false));
                }
            }
        }
    }

    private void repetidas(Piezas archivo) {
        archivo.porMomento().forEach((momento, suyas) -> {
            Map<String, Pieza> vistas = new HashMap<>();
            for (Pieza una : suyas) {
                for (String texto : una.textos()) {
                    Pieza otra = vistas.putIfAbsent(texto, una);
                    if (otra != null && otra.si().equals(una.si())) {
                        problemas.add(new Problema(archivo.archivo(), una.linea(), "«" + texto + "» ya está en la línea " + otra.linea() + ", para el mismo caso", false));
                    }
                }
            }
        });
    }
}
