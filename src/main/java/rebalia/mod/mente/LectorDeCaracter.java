package rebalia.mod.mente;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import rebalia.mod.datos.Campos;
import rebalia.mod.datos.Nodo;
import rebalia.mod.datos.Parecidos;

/** Lee cómo es alguien y qué le importa. */
public final class LectorDeCaracter {
    private LectorDeCaracter() {
    }

    static Rasgo rasgo(Campos campos, String campo) {
        String escrito = campos.texto(campo, null);
        Rasgo rasgo = escrito == null ? null : Rasgo.conNombre(escrito);
        if (escrito != null && rasgo == null) {
            noEsRasgo(campos, campo, escrito);
        }
        return rasgo;
    }

    static void noEsRasgo(Campos campos, String campo, String escrito) {
        campos.error(campos.linea(campo), "no conozco el rasgo «" + escrito + "». Puede ser: " + String.join(", ", Rasgo.nombres())
                + Parecidos.pista(escrito, Rasgo.nombres()));
    }

    /** Un número de 0 a 100, o «bajo», «normal» o «alto». */
    public static Map<Rasgo, Integer> caracter(Campos campos) {
        Map<Rasgo, Integer> escrito = new HashMap<>();
        for (String nombre : List.copyOf(campos.nombres())) {
            Rasgo rasgo = Rasgo.conNombre(nombre);
            Nodo nodo = campos.nodo(nombre);
            if (rasgo == null) {
                noEsRasgo(campos, nombre, nombre);
                continue;
            }
            escrito.put(rasgo, cuanto(campos, nombre, nodo));
        }
        return escrito;
    }

    /** Lo que le importa a alguien, con la misma escala. Qué nombres existen se revisa después, con {@link #revisar}. */
    static Map<String, Integer> valores(Campos campos) {
        Map<String, Integer> escrito = new HashMap<>();
        for (String nombre : List.copyOf(campos.nombres())) {
            escrito.put(nombre, cuanto(campos, nombre, campos.nodo(nombre)));
        }
        return escrito;
    }

    private static int cuanto(Campos campos, String nombre, Nodo nodo) {
        String valor = nodo != null && nodo.esTexto() ? nodo.texto().strip() : "";
        return switch (valor) {
            case "alto" -> 80;
            case "normal" -> 50;
            case "bajo" -> 20;
            default -> {
                boolean sirve = valor.matches("\\d{1,2}|100");
                if (!sirve) {
                    campos.error(campos.linea(nombre), "«" + nombre + "» puede ser «bajo», «normal», «alto» o un número de 0 a 100");
                }
                yield sirve ? Integer.parseInt(valor) : 50;
            }
        };
    }

    /** Un mapa de nombres a números, como «valores: {paz: -1, justicia: 0.5}». */
    static Map<String, Double> numeros(Campos campos, String campo, double tope) {
        Campos suyo = campos.dentro(campo);
        Map<String, Double> todos = new HashMap<>();
        if (suyo != null) {
            for (String nombre : List.copyOf(suyo.nombres())) {
                todos.put(nombre, suyo.numero(nombre, 0, -tope, tope));
            }
        }
        return todos;
    }

    /** Lo que dice un nombre que no está en valores.yml, o null si está. */
    public static String revisar(String valor, Set<String> conocidos) {
        return conocidos.contains(valor) ? null : "no conozco el valor «" + valor + "». Puede ser: " + String.join(", ", new TreeSet<>(conocidos))
                + Parecidos.pista(valor, conocidos) + ". Se agregan en mente/valores.yml";
    }
}
