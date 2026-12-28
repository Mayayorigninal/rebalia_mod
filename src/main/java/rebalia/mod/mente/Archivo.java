package rebalia.mod.mente;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

/**
 * Pasa una comunidad a mapas, listas, textos y números, para guardarla con el mundo, y de regreso. Los nombres son cortos
 * porque se repiten miles de veces.
 */
public final class Archivo {
    /** Sube cuando cambie lo que se guarda, para saber cómo leer un mundo de antes. */
    private static final int VERSION = 1;

    private Archivo() {
    }

    // ---- Guardar ----

    public static Map<String, Object> de(Comunidad pueblo) {
        Map<String, Object> todo = new HashMap<>();
        todo.put("version", VERSION);
        todo.put("hora", pueblo.calendario.ahora());
        todo.put("jugadores", new HashMap<>(pueblo.calendario.deJugadores()));
        todo.put("numeros", pueblo.numeros);
        todo.put("ultima_pena", pueblo.ultimaPena);
        todo.put("relevos", new HashMap<>(pueblo.relevos));
        Map<String, Object> nombres = new HashMap<>();
        pueblo.nombres.forEach((persona, quien) -> nombres.put(persona, (quien.mujer() ? "f" : "m") + quien.nombre()));
        todo.put("nombres", nombres);
        todo.put("noticias", pueblo.noticias.stream().map(una -> List.<Object>of(Integer.toString(una.numero()), una.hecho(),
                vacio(una.quien()), vacio(una.victima()), Long.toString(una.cuando()))).toList());
        Map<String, Object> mentes = new HashMap<>();
        pueblo.mentes.forEach((persona, una) -> mentes.put(persona, de(una)));
        todo.put("mentes", mentes);
        return todo;
    }

    private static Map<String, Object> de(Mente una) {
        Map<String, Object> todo = new HashMap<>();
        todo.put("rasgos", texto(una.caracter.valores()));
        todo.put("importa", texto(una.caracter.importa().stream().map(Enum::ordinal).toList()));
        todo.put("estres", una.estres);
        todo.put("crisis", una.enCrisis);
        Map<String, Object> satisfecha = new HashMap<>();
        una.satisfecha.forEach((cual, cuando) -> satisfecha.put(cual.nombre(), cuando));
        todo.put("satisfecha", satisfecha);
        Map<String, Object> lazos = new HashMap<>();
        una.lazos.forEach((otra, lazo) -> lazos.put(otra, corto(lazo.aprecio()) + " " + lazo.trato() + " "
                + (lazo.es() == null ? -1 : lazo.es().ordinal()) + " " + lazo.cuando()));
        todo.put("lazos", lazos);
        todo.put("vivencias", una.vivencias.stream().map(cosa -> List.<Object>of(cosa.hecho(), vacio(cosa.quien()), vacio(cosa.victima()),
                cosa.via().ordinal() + " " + cosa.emocion().ordinal() + " " + corto(cosa.fuerza()) + " " + cosa.cuando() + " " + cosa.veces())).toList());
        Map<String, Object> noticias = new HashMap<>();
        una.noticias.forEach((numero, deQuien) -> noticias.put(Integer.toString(numero), deQuien));
        todo.put("noticias", noticias);
        todo.put("contadas", List.copyOf(una.contadas));
        return todo;
    }

    private static String vacio(String texto) {
        return texto == null ? "" : texto;
    }

    private static String corto(double numero) {
        return Double.toString(Math.round(numero * 100) / 100.0);
    }

    private static String texto(List<Integer> numeros) {
        return String.join(" ", numeros.stream().map(String::valueOf).toList());
    }

    // ---- Leer ----

    /** Lo que no se entienda se salta: es mejor que alguien olvide algo a que el mundo no abra. */
    public static Comunidad leer(Map<String, ?> todo, Random azar) {
        Map<String, Long> jugadores = new HashMap<>();
        mapa(todo, "jugadores").forEach((uno, hora) -> jugadores.put(uno, ((Number) hora).longValue()));
        var pueblo = new Comunidad(new Calendario((long) numero(todo, "hora"), jugadores), azar);
        pueblo.numeros = (int) numero(todo, "numeros");
        pueblo.ultimaPena = (long) numero(todo, "ultima_pena");
        mapa(todo, "relevos").forEach((id, cual) -> pueblo.relevos.put(id, ((Number) cual).intValue()));
        mapa(todo, "nombres").forEach((persona, quien) ->
                pueblo.nombres.put(persona, new Quien(quien.toString().substring(1), quien.toString().charAt(0) == 'f')));
        for (Object una : lista(todo, "noticias")) {
            List<?> partes = (List<?>) una;
            pueblo.noticias.add(new Noticia(Integer.parseInt(partes.get(0).toString()), partes.get(1).toString(), nulo(partes.get(2)),
                    nulo(partes.get(3)), Long.parseLong(partes.get(4).toString())));
        }
        mapa(todo, "mentes").forEach((persona, una) -> pueblo.mentes.put(persona, mente(persona, comoMapa(una))));
        return pueblo;
    }

    private static Mente mente(String persona, Map<String, ?> todo) {
        Set<Importa> importa = EnumSet.noneOf(Importa.class);
        numeros(todo, "importa").forEach(cual -> importa.add(Importa.values()[cual]));
        Mente una = new Mente(persona, Caracter.de(numeros(todo, "rasgos"), importa));
        una.estres = numero(todo, "estres");
        una.enCrisis = (int) numero(todo, "crisis");
        Map<String, ?> satisfecha = mapa(todo, "satisfecha");
        for (Necesidad cual : Necesidad.values()) {
            if (satisfecha.get(cual.nombre()) instanceof Number cuando) {
                una.satisfecha.put(cual, cuando.longValue());
            }
        }
        mapa(todo, "lazos").forEach((otra, lazo) -> {
            String[] partes = lazo.toString().split(" ");
            int es = Integer.parseInt(partes[2]);
            una.lazos.put(otra, new Lazo(Double.parseDouble(partes[0]), Integer.parseInt(partes[1]), es < 0 ? null : Parentesco.values()[es],
                    Long.parseLong(partes[3])));
        });
        for (Object cosa : lista(todo, "vivencias")) {
            List<?> partes = (List<?>) cosa;
            String[] numeros = partes.get(3).toString().split(" ");
            una.vivencias.add(new Vivencia(partes.get(0).toString(), nulo(partes.get(1)), nulo(partes.get(2)),
                    Vivencia.Via.values()[Integer.parseInt(numeros[0])], Emocion.values()[Integer.parseInt(numeros[1])],
                    Double.parseDouble(numeros[2]), Long.parseLong(numeros[3]), Integer.parseInt(numeros[4])));
        }
        mapa(todo, "noticias").forEach((numero, deQuien) -> una.noticias.put(Integer.parseInt(numero), deQuien.toString()));
        lista(todo, "contadas").forEach(cual -> una.contadas.add(cual.toString()));
        return una;
    }

    private static String nulo(Object texto) {
        return texto.toString().isEmpty() ? null : texto.toString();
    }

    private static double numero(Map<String, ?> todo, String campo) {
        return todo.get(campo) instanceof Number numero ? numero.doubleValue() : 0;
    }

    private static List<Integer> numeros(Map<String, ?> todo, String campo) {
        List<Integer> todos = new ArrayList<>();
        for (String uno : String.valueOf(todo.get(campo)).split(" ")) {
            if (uno.matches("\\d+")) {
                todos.add(Integer.parseInt(uno));
            }
        }
        return todos;
    }

    private static List<?> lista(Map<String, ?> todo, String campo) {
        return todo.get(campo) instanceof List<?> lista ? lista : List.of();
    }

    private static Map<String, ?> mapa(Map<String, ?> todo, String campo) {
        return todo.get(campo) == null ? Map.of() : comoMapa(todo.get(campo));
    }

    private static Map<String, ?> comoMapa(Object uno) {
        Map<String, Object> mapa = new TreeMap<>();
        ((Map<?, ?>) uno).forEach((clave, valor) -> mapa.put(clave.toString(), valor));
        return mapa;
    }
}
