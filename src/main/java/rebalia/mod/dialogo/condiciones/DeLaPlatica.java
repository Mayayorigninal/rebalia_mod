package rebalia.mod.dialogo.condiciones;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import rebalia.mod.datos.Faena;
import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.dialogo.Menciones;
import rebalia.mod.mente.AccionDelMenu;
import rebalia.mod.mente.Conclusion;
import rebalia.mod.mente.Emocion;
import rebalia.mod.mente.Fe;
import rebalia.mod.mente.Papel;
import rebalia.mod.mente.Respuesta;
import rebalia.mod.mente.Trato;
import rebalia.mod.mente.Voz;

/**
 * Algo de la plática en curso: «trato: amigo», «rol: familia», «voz: seco». Son muchas y todas se preguntan igual, así que
 * comparten este archivo. Quien no tiene mente no cumple ninguna.
 *
 * @param valores basta con uno
 */
public record DeLaPlatica(String campo, List<String> valores) implements Condicion {
    private static final List<String> SI_NO = List.of("sí", "no");

    /**
     * @param validos lo que se puede escribir; vacía si depende de otros archivos
     * @param peso    cuánto cuenta para escoger la frase que mejor viene al caso
     * @param todos   si la usa una frase que diría cualquiera
     */
    private record Campo(List<String> validos, int peso, boolean todos) {
    }

    private static final Map<String, Campo> CAMPOS = new TreeMap<>(Map.ofEntries(
            Map.entry("a", new Campo(List.of(), 1, true)),
            Map.entry("animo", new Campo(List.of("bien", "normal", "mal"), 1, true)),
            Map.entry("ayer", new Campo(SI_NO, 1, false)),
            Map.entry("cree", new Campo(SI_NO, 1, true)),
            Map.entry("devocion", new Campo(Fe.Devocion.nombres(), 1, true)),
            Map.entry("emo", new Campo(emociones(), 1, true)),
            Map.entry("emo2", new Campo(Emocion.nombres(), 1, true)),
            Map.entry("faena", new Campo(Arrays.stream(Faena.values()).map(Faena::nombre).toList(), 1, true)),
            Map.entry("fe", new Campo(List.of(), 1, false)),
            Map.entry("fin", new Campo(fines(), 1, true)),
            Map.entry("fue", new Campo(List.of("malo", "bueno"), 1, true)),
            Map.entry("grado", new Campo(List.of("0", "1", "2", "3"), 1, false)),
            Map.entry("habla_con", new Campo(List.of("padre", "madre"), 1, false)),
            Map.entry("idea", new Campo(Conclusion.Clase.nombres(), 1, true)),
            Map.entry("le_cae", new Campo(List.of("bien", "igual", "mal"), 1, true)),
            Map.entry("otra_vez", new Campo(SI_NO, 1, false)),
            Map.entry("rel", new Campo(List.of("nada", "novios", "pareja", "hijo", "familia", "enemigo"), 3, true)),
            Map.entry("rol", new Campo(Papel.nombres(), 2, true)),
            Map.entry("soy", new Campo(List.of("padre", "madre"), 1, true)),
            Map.entry("suceso", new Campo(List.of(), 2, false)),
            Map.entry("tema", new Campo(List.of("pendiente", "conclusion"), 2, true)),
            Map.entry("trae", new Campo(List.of("foto", "video", "texto"), 1, true)),
            Map.entry("trato", new Campo(Trato.nombres(), 1, true)),
            Map.entry("via", new Campo(List.of("vivido", "visto", "oido"), 1, true)),
            Map.entry("voz", new Campo(Voz.nombres(), 2, false))));

    /** Para explicar por qué se dijo algo. */
    private static final Map<String, String> QUE_ES = Map.ofEntries(
            Map.entry("a", "contesta a"), Map.entry("animo", "su ánimo"), Map.entry("ayer", "hablaron ayer"), Map.entry("cree", "te creyó"),
            Map.entry("devocion", "su devoción"), Map.entry("emo", "siente por lo que pasó"), Map.entry("emo2", "y también"), Map.entry("faena", "su oficio"),
            Map.entry("fe", "su fe"), Map.entry("fin", "cómo lo tomó"), Map.entry("fue", "lo que pasó fue"), Map.entry("grado", "qué tan exagerado se lo contaron"),
            Map.entry("habla_con", "le habla a su"), Map.entry("idea", "lo que ahora piensa de ti"), Map.entry("le_cae", "esa persona le cae"),
            Map.entry("otra_vez", "hablaron hace un rato"), Map.entry("rel", "qué eres de esa persona"), Map.entry("rol", "su papel en lo que pasó"),
            Map.entry("soy", "es"), Map.entry("suceso", "lo que pasó"), Map.entry("tema", "tiene algo que decirte"), Map.entry("trae", "lo que publicaste es"),
            Map.entry("trato", "cómo te trata"),
            Map.entry("via", "cómo lo supo"));

    private static List<String> emociones() {
        List<String> todas = new ArrayList<>(Emocion.nombres());
        todas.add("calma");
        return List.copyOf(todas);
    }

    private static List<String> fines() {
        List<String> todos = new ArrayList<>(AccionDelMenu.Fin.nombres());
        todos.addAll(Respuesta.FINES);
        return List.copyOf(todos);
    }

    public static Set<String> campos() {
        return CAMPOS.keySet();
    }

    /** Lo que se puede escribir en ese campo; vacía si depende de otros archivos. */
    public static List<String> validos(String campo) {
        return CAMPOS.get(campo).validos;
    }

    public static Condicion leer(String campo, Lectura lectura) {
        List<String> validos = CAMPOS.get(campo).validos;
        List<String> escritos = validos.isEmpty() ? lectura.campos().textos(campo)
                : validos == SI_NO ? List.of(lectura.campos().siNo(campo, true) ? "sí" : "no") : lectura.unoDe(campo, validos);
        Menciones.Tipo tipo = switch (campo) {
            case "suceso" -> Menciones.Tipo.HECHO;
            case "fe" -> Menciones.Tipo.FE;
            case "a" -> Menciones.Tipo.ACCION;
            default -> null;
        };
        if (tipo != null) {
            escritos.forEach(uno -> lectura.menciones().agregar(tipo, uno, lectura.campos().linea(campo)));
        }
        return new DeLaPlatica(campo, List.copyOf(escritos));
    }

    /** Si eso no depende de cómo es alguien. */
    public static boolean esDeTodos(Condicion si) {
        return si == Condicion.SIEMPRE || si instanceof DeLaPlatica una && CAMPOS.get(una.campo).todos
                || si instanceof Todas varias && varias.condiciones().stream().allMatch(DeLaPlatica::esDeTodos);
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        String actual = contexto.deLaPlatica(campo);
        return actual != null && valores.contains(actual);
    }

    /** «voz» no sale: es el tono, y se enseña aparte. */
    @Override
    public List<String> explicar(Contexto contexto) {
        return campo.equals("voz") ? List.of() : List.of(QUE_ES.getOrDefault(campo, campo) + ": " + contexto.deLaPlatica(campo).replace('_', ' '));
    }

    @Override
    public String vozQuePide() {
        return campo.equals("voz") ? valores.getFirst() : "";
    }

    @Override
    public int peso() {
        return CAMPOS.get(campo).peso;
    }
}
