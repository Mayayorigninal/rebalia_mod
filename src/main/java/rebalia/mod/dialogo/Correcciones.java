package rebalia.mod.dialogo;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

import rebalia.mod.datos.Hoja;

/**
 * Las frases que alguien corrigió desde el juego. No cambian el archivo donde está cada una: se guardan aparte, en
 * correcciones/, con su código y lo que decían, y se ponen en su lugar al decirlas. Por eso una frase corregida sigue
 * contando como la misma para no repetirla. No cambia: corregir algo da otra.
 */
public final class Correcciones {
    public static final Correcciones NINGUNA = new Correcciones(Map.of());

    private record Clave(String donde, String antes) {
        static Clave de(Origen origen, String antes) {
            return new Clave(origen.donde(), antes);
        }
    }

    private final Map<Clave, Correccion> todas;

    private Correcciones(Map<Clave, Correccion> todas) {
        this.todas = todas;
    }

    public static Correcciones de(Collection<Correccion> varias) {
        Map<Clave, Correccion> todas = new LinkedHashMap<>();
        varias.forEach(una -> todas.put(Clave.de(una.origen(), una.antes()), una));
        return new Correcciones(todas);
    }

    public List<Correccion> todas() {
        return List.copyOf(todas.values());
    }

    /** Null si nadie la ha tocado. */
    public Correccion de(Origen origen, String antes) {
        return todas.isEmpty() ? null : todas.get(Clave.de(origen, antes));
    }

    public boolean esVacia() {
        return todas.isEmpty();
    }

    public boolean noGusta(Origen origen, String antes) {
        Correccion una = de(origen, antes);
        return una != null && una.noMeGusta();
    }

    /** Estas y esa otra, que reemplaza a la que ya hubiera. Si no cambia ni marca nada, la quita. */
    public Correcciones con(Correccion una) {
        Map<Clave, Correccion> otras = new LinkedHashMap<>(todas);
        if (una.ahora() == null && !una.noMeGusta()) {
            otras.remove(Clave.de(una.origen(), una.antes()));
        } else {
            otras.put(Clave.de(una.origen(), una.antes()), una);
        }
        return new Correcciones(otras);
    }

    /** Lo que se dice en lugar de esa frase. */
    public Trozo trozo(Origen origen, String original, UnaryOperator<String> llenar) {
        return trozo(origen, original, llenar, false);
    }

    /** Lo mismo, con sus huecos llenos de lo que hay en esa plática. */
    public Trozo trozo(Origen origen, String original, Contexto contexto) {
        Correccion una = de(origen, original);
        String dice = una == null || una.ahora() == null ? original : una.ahora();
        // Antes de llenarla: al contar un chisme deja de tenerlo pendiente.
        var clase = Textos.clase(dice, contexto);
        // Si la corrigen a media charla, debe seguir contando el mismo.
        String chisme = Textos.chisme(dice, contexto);
        return trozo(origen, original, texto -> Textos.llenar(Textos.poner(texto, "chisme", chisme), contexto)).como(clase);
    }

    Trozo trozo(Origen origen, String original, UnaryOperator<String> llenar, boolean dentro) {
        Correccion una = de(origen, original);
        String texto = una == null || una.ahora() == null ? original : una.ahora();
        return new Trozo(origen, original, texto, una != null && una.noMeGusta(), llenar.apply(texto), dentro, Parte.Clase.DICHO, null, llenar);
    }

    /** Las que no están marcadas, o todas si no hay otra. */
    <T> List<T> sinLasQueNoGustan(List<T> frases, Predicate<T> noGusta) {
        if (todas.isEmpty()) {
            return frases;
        }
        List<T> buenas = frases.stream().filter(noGusta.negate()).toList();
        return buenas.isEmpty() ? frases : buenas;
    }

    /** El archivo entero, como lo lee {@link LectorDeCorrecciones}. */
    public String enArchivo() {
        List<String> renglones = new ArrayList<>(List.of(
                "# Las frases corregidas desde el juego. Este archivo lo escribe el juego: los comentarios que agregues se pierden.",
                "# «c» es el código de la frase, «antes» lo que decía y «ahora» lo que dice. Para volver a la de antes, borra su renglón.",
                "correcciones:"));
        for (Correccion una : todas.values()) {
            Origen origen = una.origen();
            var renglon = new StringBuilder("  - {");
            if (!origen.codigo().isEmpty()) {
                renglon.append("c: ").append(Hoja.citar(origen.codigo())).append(", ");
            }
            if (!origen.momento().isEmpty()) {
                renglon.append("m: ").append(Hoja.citar(origen.momento())).append(", ");
            }
            renglon.append("archivo: ").append(Hoja.citar(origen.archivo())).append(", antes: ").append(entreComillas(una.antes()));
            if (una.ahora() != null) {
                renglon.append(", ahora: ").append(entreComillas(una.ahora()));
            }
            if (una.noMeGusta()) {
                renglon.append(", no_me_gusta: sí");
            }
            renglones.add(renglon.append(", quien: ").append(Hoja.citar(una.quien())).append("}").toString());
        }
        return todas.isEmpty() ? String.join("\n", renglones) + " []\n" : String.join("\n", renglones) + "\n";
    }

    /** Siempre con comillas, para que se lea como las demás frases. */
    private static String entreComillas(String texto) {
        String citado = Hoja.citar(texto);
        return citado.startsWith("\"") ? citado : "\"" + citado + "\"";
    }
}
