package rebalia.mod.mente;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import rebalia.mod.datos.Actividad;

/**
 * Pasa una comunidad a mapas, listas, textos y números, para guardarla con el mundo, y de regreso. Los nombres son cortos
 * porque se repiten miles de veces.
 */
public final class Archivo {
    /** Sube cuando cambie lo que se guarda, para saber cómo leer un mundo de antes. */
    private static final int VERSION = 2;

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
        Map<String, Object> unicas = new HashMap<>();
        pueblo.unicas.forEach((frase, persona) -> unicas.put(frase.toString(), persona));
        todo.put("unicas", unicas);
        Map<String, Object> nombres = new HashMap<>();
        pueblo.nombres.forEach((persona, quien) -> nombres.put(persona, (quien.mujer() ? "f" : "m") + quien.nombre()));
        todo.put("nombres", nombres);
        todo.put("sucesos", pueblo.sucesos.values().stream().map(uno -> List.<Object>of(uno.acto(), vacio(uno.autor()), vacio(uno.victima()),
                vacio(uno.beneficia()), vacio(uno.lugar()), uno.numero() + " " + uno.causadoPor() + " " + uno.cuando())).toList());
        Map<String, Object> mentes = new HashMap<>();
        pueblo.mentes.forEach((persona, una) -> mentes.put(persona, de(una)));
        todo.put("mentes", mentes);
        return todo;
    }

    private static Map<String, Object> de(Mente una) {
        Map<String, Object> todo = new HashMap<>();
        todo.put("rasgos", String.join(" ", una.propio.rasgos().stream().map(String::valueOf).toList()));
        todo.put("valores", new HashMap<>(una.propio.valores()));
        todo.put("estres", una.estres);
        todo.put("crisis", una.enCrisis);
        Map<String, Object> satisfecha = new HashMap<>();
        una.satisfecha.forEach((cual, cuando) -> satisfecha.put(cual.nombre(), cuando));
        todo.put("satisfecha", satisfecha);
        Map<String, Object> lazos = new HashMap<>();
        una.lazos.forEach((otra, lazo) -> lazos.put(otra, corto(lazo.carino()) + " " + corto(lazo.confianza()) + " " + corto(lazo.respeto())
                + " " + corto(lazo.miedo()) + " " + corto(lazo.gusta()) + " " + lazo.trato() + " " + (lazo.es() == null ? -1 : lazo.es().ordinal()) + " " + lazo.cuando()));
        todo.put("lazos", lazos);
        todo.put("vivencias", una.vivencias.stream().map(cosa -> List.<Object>of(cosa.hecho(), vacio(cosa.quien()), vacio(cosa.victima()),
                cosa.via().ordinal() + " " + cosa.emocion().ordinal() + " " + corto(cosa.fuerza()) + " " + cosa.cuando() + " " + cosa.veces()
                        + " " + cosa.suceso() + " " + (cosa.segunda() == null ? -1 : cosa.segunda().ordinal()))).toList());
        todo.put("versiones", una.versiones.values().stream().map(cosa -> List.<Object>of(vacio(cosa.culpa()), vacio(cosa.de()),
                cosa.suceso() + " " + cosa.grado() + " " + cosa.via().ordinal() + " " + corto(cosa.seguro()) + " " + cosa.saltos() + " " + cosa.cuando())).toList());
        todo.put("ideas", new HashMap<>(una.ideas));
        Map<String, Object> dicho = new HashMap<>();
        una.dicho.forEach((otra, suyo) -> dicho.put(otra, suyo.cuando + " " + suyo.hablado + suyo.frases.stream().map(cual -> " " + cual).reduce("", String::concat)));
        todo.put("dicho", dicho);
        Map<String, Object> conclusiones = new HashMap<>();
        una.conclusiones.forEach((otra, cual) -> conclusiones.put(otra, cual.clase().ordinal() + (cual.dicha() ? " 1" : " 0")));
        todo.put("conclusiones", conclusiones);
        Map<String, Object> avisos = new HashMap<>();
        una.avisos.forEach((cual, ya) -> avisos.put(cual, ya ? 1 : 0));
        todo.put("avisos", avisos);
        todo.put("separados", List.copyOf(una.separados));
        todo.put("sin_confiar", una.sinConfiar);
        todo.put("cambios", una.cambios.stream().map(uno -> List.<Object>of(uno.punto(), uno.motivo(), vacio(uno.con()), uno.desde() + " " + uno.hasta()
                + " " + uno.actividad().ordinal() + " " + uno.que().ordinal() + (uno.urgente() ? " 1" : " 0"))).toList());
        todo.put("atendido", una.atendido);
        if (una.meta != null) {
            todo.put("meta", List.of(una.meta.que().ordinal() + " " + una.meta.intentos() + " " + una.meta.vence(), una.meta.con()));
        }
        todo.put("contadas", List.copyOf(una.contadas));
        return todo;
    }

    private static String vacio(String texto) {
        return texto == null ? "" : texto;
    }

    private static String corto(double numero) {
        return Double.toString(Math.round(numero * 100) / 100.0);
    }

    // ---- Leer ----

    /** Lo que no se entienda se salta: es mejor que alguien olvide algo a que el mundo no abra. */
    public static Comunidad leer(Map<String, ?> todo, Random azar) {
        Map<String, Long> jugadores = new HashMap<>();
        mapa(todo, "jugadores").forEach((uno, hora) -> jugadores.put(uno, ((Number) hora).longValue()));
        var pueblo = new Comunidad(new Calendario((long) numero(todo, "hora"), jugadores), azar);
        pueblo.numeros = (int) numero(todo, "numeros");
        pueblo.ultimaPena = (long) numero(todo, "ultima_pena");
        mapa(todo, "unicas").forEach((frase, persona) -> pueblo.unicas.put(Integer.parseInt(frase), persona.toString()));
        mapa(todo, "relevos").forEach((id, cual) -> pueblo.relevos.put(id, ((Number) cual).intValue()));
        mapa(todo, "nombres").forEach((persona, quien) ->
                pueblo.nombres.put(persona, new Quien(quien.toString().substring(1), quien.toString().charAt(0) == 'f')));
        for (Object uno : lista(todo, "sucesos")) {
            List<?> partes = (List<?>) uno;
            String[] numeros = partes.get(5).toString().split(" ");
            int numero = Integer.parseInt(numeros[0]);
            pueblo.sucesos.put(numero, new Suceso(numero, partes.get(0).toString(), nulo(partes.get(1)), nulo(partes.get(2)), nulo(partes.get(3)),
                    Integer.parseInt(numeros[1]), nulo(partes.get(4)), Long.parseLong(numeros[2])));
        }
        boolean deAntes = numero(todo, "version") < VERSION;
        mapa(todo, "mentes").forEach((persona, una) -> pueblo.mentes.put(persona, mente(persona, comoMapa(una), deAntes)));
        return pueblo;
    }

    /** @param deAntes si es de cuando solo había aprecio y cada noticia era igual para todos */
    private static Mente mente(String persona, Map<String, ?> todo, boolean deAntes) {
        Map<String, Integer> valores = new HashMap<>();
        mapa(todo, "valores").forEach((cual, cuanto) -> valores.put(cual, ((Number) cuanto).intValue()));
        Mente una = new Mente(persona, Caracter.de(numeros(todo, "rasgos"), valores));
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
            int trato = deAntes ? 1 : 5;
            int es = Integer.parseInt(partes[trato + 1]);
            Parentesco suyo = es < 0 ? null : Parentesco.values()[es];
            long cuando = Long.parseLong(partes[trato + 2]);
            una.lazos.put(otra, deAntes ? Lazo.nuevo(Double.parseDouble(partes[0]), suyo, cuando) : new Lazo(Double.parseDouble(partes[0]),
                    Double.parseDouble(partes[1]), Double.parseDouble(partes[2]), Double.parseDouble(partes[3]), Double.parseDouble(partes[4]),
                    Integer.parseInt(partes[trato]), suyo, cuando));
        });
        for (Object cosa : lista(todo, "vivencias")) {
            List<?> partes = (List<?>) cosa;
            String[] numeros = partes.get(3).toString().split(" ");
            int segunda = deAntes ? -1 : Integer.parseInt(numeros[6]);
            una.vivencias.add(new Vivencia(partes.get(0).toString(), deAntes ? 0 : Integer.parseInt(numeros[5]), nulo(partes.get(1)), nulo(partes.get(2)),
                    Vivencia.Via.values()[Integer.parseInt(numeros[0])], Emocion.values()[Integer.parseInt(numeros[1])],
                    segunda < 0 ? null : Emocion.values()[segunda],
                    Double.parseDouble(numeros[2]), Long.parseLong(numeros[3]), Integer.parseInt(numeros[4])));
        }
        for (Object cosa : lista(todo, "versiones")) {
            List<?> partes = (List<?>) cosa;
            String[] numeros = partes.get(2).toString().split(" ");
            int suceso = Integer.parseInt(numeros[0]);
            una.versiones.put(suceso, new Version(suceso, nulo(partes.get(0)), Integer.parseInt(numeros[1]), Vivencia.Via.values()[Integer.parseInt(numeros[2])],
                    nulo(partes.get(1)), Double.parseDouble(numeros[3]), Integer.parseInt(numeros[4]), Long.parseLong(numeros[5])));
        }
        mapa(todo, "dicho").forEach((otra, suyo) -> {
            LoDicho nuevo = una.dicho(otra);
            String[] partes = suyo.toString().split(" ");
            nuevo.cuando = Long.parseLong(partes[0]);
            nuevo.hablado = Long.parseLong(partes[1]);
            Arrays.stream(partes).skip(2).forEach(cual -> nuevo.frases.add(Integer.parseInt(cual)));
        });
        mapa(todo, "ideas").forEach((otra, cuanto) -> una.ideas.put(otra, ((Number) cuanto).doubleValue()));
        mapa(todo, "conclusiones").forEach((otra, cual) -> una.conclusiones.put(otra,
                new Conclusion(Conclusion.Clase.values()[cual.toString().charAt(0) - '0'], cual.toString().endsWith("1"))));
        mapa(todo, "avisos").forEach((cual, dicho) -> una.avisos.put(cual, ((Number) dicho).intValue() != 0));
        lista(todo, "separados").forEach(otra -> una.separados.add(otra.toString()));
        una.sinConfiar = (int) numero(todo, "sin_confiar");
        una.atendido = (long) numero(todo, "atendido");
        for (Object cosa : lista(todo, "cambios")) {
            List<?> partes = (List<?>) cosa;
            String[] numeros = partes.get(3).toString().split(" ");
            una.cambios.add(new Cambio(Long.parseLong(numeros[0]), Long.parseLong(numeros[1]), partes.get(0).toString(),
                    Actividad.conNumero(Integer.parseInt(numeros[2])), partes.get(1).toString(), nulo(partes.get(2)), numeros[4].equals("1"),
                    Proposito.values()[Integer.parseInt(numeros[3])]));
        }
        List<?> meta = lista(todo, "meta");
        if (!meta.isEmpty()) {
            String[] numeros = meta.get(0).toString().split(" ");
            una.meta = new Meta(Proposito.values()[Integer.parseInt(numeros[0])], meta.get(1).toString(), Integer.parseInt(numeros[1]), Long.parseLong(numeros[2]));
        }
        if (!deAntes) {
            lista(todo, "contadas").forEach(cual -> una.contadas.add(cual.toString()));
        }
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
