package rebalia.mod.dialogo;

import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.MatchResult;
import java.util.stream.Collectors;

/**
 * Lo que alguien cambió de una frase, o que no le gusta.
 *
 * @param antes     lo que decía, con sus huecos
 * @param ahora     lo que dice, o null si sigue igual
 * @param noMeGusta si se marcó para rehacerla. Mientras, solo se dice cuando no hay otra
 */
public record Correccion(Origen origen, String antes, String ahora, boolean noMeGusta, String quien) {
    public static final int LARGO_MAXIMO = 400;
    /** Siempre hay con qué llenarlos. */
    private static final Set<String> SIEMPRE = Set.of("jugador", "npc");

    /** Deja el texto como se guarda. @throws IllegalArgumentException si no sirve, con lo que hay que cambiar */
    public static String limpiar(Origen origen, String antes, String texto) {
        String limpio = Textos.enMinusculas(texto.replaceAll("\\s+", " ").strip());
        if (limpio.isEmpty()) {
            throw new IllegalArgumentException("La frase quedó vacía. Si no quieres que la diga, márcala con «No me gusta»");
        }
        if (limpio.length() > LARGO_MAXIMO) {
            throw new IllegalArgumentException("La frase es muy larga: tiene " + limpio.length() + " letras y caben " + LARGO_MAXIMO);
        }
        Set<String> puede = huecos(antes);
        if (!origen.momento().equals(LectorDePiezas.HOY)) {
            puede.addAll(SIEMPRE);
        }
        Set<String> sobran = huecos(limpio);
        sobran.removeAll(puede);
        if (!sobran.isEmpty()) {
            throw new IllegalArgumentException("En esta frase no se puede usar " + conLlaves(sobran)
                    + (puede.isEmpty() ? ", ni nada entre llaves" : ". Puede llevar: " + conLlaves(puede)));
        }
        return limpio;
    }

    /** Lo que esa frase lleva entre llaves. */
    private static Set<String> huecos(String texto) {
        return Textos.HUECO.matcher(texto).results().map((MatchResult uno) -> uno.group(1)).collect(Collectors.toCollection(HashSet::new));
    }

    private static String conLlaves(Set<String> huecos) {
        return new TreeSet<>(huecos).stream().map(uno -> "{" + uno + "}").collect(Collectors.joining(", "));
    }
}
