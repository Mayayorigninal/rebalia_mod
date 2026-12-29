package rebalia.mod.dialogo;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import rebalia.mod.mente.Interior;
import rebalia.mod.mente.Perfil;
import rebalia.mod.mente.Voz;

/** Cómo estaba alguien al decir algo, con qué tono y por qué dijo eso. Se guarda junto a la frase, porque después ya cambió. */
public final class AlDecirlo {
    /** El único dato que no es para cualquiera: cuenta lo que esa persona se guarda. Solo lo ve quien puede editar. */
    public static final String PORQUE = "porque";

    private AlDecirlo() {
    }

    /** @return vacía si no tiene mente */
    public static List<Perfil.Dato> comoEsta(Interior interior) {
        return interior == null ? List.of() : Perfil.alHablar(interior);
    }

    /**
     * Lo mismo, con lo que se sabe de esa frase.
     *
     * @param estaba lo que dio {@link #comoEsta} antes de que la dijera: con solo saludarlo ya lo conoce
     */
    public static List<Perfil.Dato> con(List<Perfil.Dato> estaba, List<Trozo> trozos) {
        if (trozos.isEmpty()) {
            return List.of();
        }
        List<Perfil.Dato> todos = new ArrayList<>();
        List<String> porque = new ArrayList<>();
        for (Perfil.Dato uno : estaba) {
            if (uno.icono().equals(PORQUE)) {
                porque.addAll(uno.detalle());
            } else {
                if (uno.icono().equals("trato")) {
                    todos.add(tono(trozos));
                }
                todos.add(uno);
            }
        }
        for (Trozo uno : trozos) {
            porque.add(uno.razon() != null ? uno.razon().explicada() : "Está escrita en " + uno.origen().archivo()
                    + ". Ahí no se elige por lo que siente, salvo que la línea lleve «si»");
        }
        todos.add(new Perfil.Dato(PORQUE, false, "Por qué dijo esto", List.copyOf(porque)));
        return List.copyOf(todos);
    }

    /** Solo lo que está escrito: si la frase no dice con qué tono va, no se inventa. */
    private static Perfil.Dato tono(List<Trozo> trozos) {
        List<Razon> razones = trozos.stream().map(Trozo::razon).filter(una -> una != null).toList();
        if (razones.stream().anyMatch(una -> una.momento().equals("chiste"))) {
            return new Perfil.Dato("tono", true, "En broma", List.of("Está contando un chiste"));
        }
        String voces = razones.stream().map(una -> Voz.conNombre(una.voz())).filter(una -> una != null).distinct().map(Voz::tono).collect(Collectors.joining(" y "));
        if (!voces.isEmpty()) {
            return new Perfil.Dato("tono", true, Character.toUpperCase(voces.charAt(0)) + voces.substring(1), List.of("La frase está escrita para quien habla así"));
        }
        return new Perfil.Dato("tono", true, "Sin tono propio", List.of(razones.isEmpty() ? "Su archivo no dice con qué tono va"
                : "La diría cualquiera: no se escribió como broma ni con ironía"));
    }
}
