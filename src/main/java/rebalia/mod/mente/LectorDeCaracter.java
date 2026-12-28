package rebalia.mod.mente;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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

    private static void noEsRasgo(Campos campos, String campo, String escrito) {
        campos.error(campos.linea(campo), "no conozco el rasgo «" + escrito + "». Puede ser: " + String.join(", ", Rasgo.nombres())
                + Parecidos.pista(escrito, Rasgo.nombres()));
    }

    /** Una lista de lo que alguien valora. */
    public static Set<Importa> importa(Campos campos, String campo) {
        Set<Importa> todo = EnumSet.noneOf(Importa.class);
        for (String escrito : campos.textos(campo)) {
            Importa uno = Importa.conNombre(escrito);
            if (uno == null) {
                campos.error(campos.linea(campo), "«" + campo + "» puede ser: " + String.join(", ", Importa.nombres())
                        + Parecidos.pista(escrito, Importa.nombres()));
            } else {
                todo.add(uno);
            }
        }
        return todo;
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
            String valor = nodo != null && nodo.esTexto() ? nodo.texto().strip() : "";
            escrito.put(rasgo, switch (valor) {
                case "alto" -> 80;
                case "normal" -> 50;
                case "bajo" -> 20;
                default -> {
                    if (!valor.matches("\\d{1,2}|100")) {
                        campos.error(campos.linea(nombre), "«" + nombre + "» puede ser «bajo», «normal», «alto» o un número de 0 a 100");
                    }
                    yield valor.matches("\\d{1,2}|100") ? Integer.parseInt(valor) : 50;
                }
            });
        }
        return escrito;
    }
}
