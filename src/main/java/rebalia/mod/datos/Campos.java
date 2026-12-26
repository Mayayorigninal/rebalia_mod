package rebalia.mod.datos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Lee los campos de un mapa YAML y anota lo que esté mal.
 * Cada lectura recuerda el nombre del campo, y {@link #cerrar()} avisa de los que nadie pidió.
 */
public final class Campos {
    private final String archivo;
    private final int linea;
    private final Map<String, Nodo> mapa;
    private final Consumer<Problema> problemas;
    private final Set<String> conocidos = new LinkedHashSet<>();

    public Campos(String archivo, Nodo nodo, Consumer<Problema> problemas) {
        this.archivo = archivo;
        this.linea = nodo.linea();
        this.problemas = problemas;
        if (nodo.esMapa()) {
            this.mapa = nodo.mapa();
        } else {
            this.mapa = Map.of();
            error(nodo.linea(), "aquí van campos con nombre, como «nombre: valor»");
        }
    }

    public String archivo() {
        return archivo;
    }

    public int linea() {
        return linea;
    }

    public int linea(String campo) {
        Nodo nodo = mapa.get(campo);
        return nodo == null ? linea : nodo.linea();
    }

    public void error(int enLinea, String mensaje) {
        problemas.accept(new Problema(archivo, enLinea, mensaje));
    }

    /** Algo raro que no impide usar el archivo. */
    public void aviso(int enLinea, String mensaje) {
        problemas.accept(new Problema(archivo, enLinea, mensaje, false));
    }

    public boolean tiene(String campo) {
        return nodo(campo) != null;
    }

    /** El valor sin interpretar, o null si falta o está vacío. */
    public Nodo nodo(String campo) {
        conocidos.add(campo);
        Nodo nodo = mapa.get(campo);
        return nodo == null || nodo.contenido() == null ? null : nodo;
    }

    public String texto(String campo, String siFalta) {
        Nodo nodo = nodo(campo);
        if (nodo == null) {
            return siFalta;
        }
        if (!nodo.esTexto()) {
            error(nodo.linea(), "«" + campo + "» debe ser un texto");
            return siFalta;
        }
        return nodo.texto().strip();
    }

    public String textoObligatorio(String campo) {
        Nodo nodo = nodo(campo);
        if (nodo == null || nodo.esTexto() && nodo.texto().isBlank()) {
            error(linea(campo), "falta «" + campo + "»");
            return "";
        }
        return texto(campo, "");
    }

    public double numero(String campo, double siFalta, double minimo, double maximo) {
        String texto = texto(campo, null);
        if (texto == null) {
            return siFalta;
        }
        double valor = numero(texto);
        if (Double.isNaN(valor)) {
            error(linea(campo), "«" + campo + "» debe ser un número y dice «" + texto + "»");
            return siFalta;
        }
        if (valor < minimo || valor > maximo) {
            error(linea(campo), "«" + campo + "» debe estar entre " + corto(minimo) + " y " + corto(maximo)
                    + ", y dice " + texto);
            return siFalta;
        }
        return valor;
    }

    public boolean siNo(String campo, boolean siFalta) {
        String texto = texto(campo, null);
        if (texto == null) {
            return siFalta;
        }
        return switch (texto.toLowerCase(Locale.ROOT)) {
            case "sí", "si", "true" -> true;
            case "no", "false" -> false;
            default -> {
                error(linea(campo), "«" + campo + "» debe ser «sí» o «no»");
                yield siFalta;
            }
        };
    }

    /** Un color como "#7a4d2b" o uno de los nombres dados. Devuelve siFalta si no está. */
    public int color(String campo, int siFalta, Map<String, Integer> nombrados) {
        String texto = texto(campo, null);
        if (texto == null) {
            return siFalta;
        }
        if (nombrados.containsKey(texto)) {
            return nombrados.get(texto);
        }
        if (!texto.matches("#[0-9A-Fa-f]{6}")) {
            error(linea(campo), "«" + campo + "» debe ser un color como \"#7a4d2b\", entre comillas"
                    + (nombrados.isEmpty() ? "" : ", o uno de estos: " + String.join(", ", nombrados.keySet())));
            return siFalta;
        }
        return Integer.parseInt(texto.substring(1), 16);
    }

    /** Acepta un solo texto o una lista de textos. */
    public List<String> textos(String campo) {
        Nodo nodo = nodo(campo);
        if (nodo == null) {
            return List.of();
        }
        if (nodo.esTexto()) {
            return List.of(nodo.texto().strip());
        }
        List<String> textos = new ArrayList<>();
        if (nodo.esLista()) {
            for (Nodo hijo : nodo.lista()) {
                if (hijo.esTexto()) {
                    textos.add(hijo.texto().strip());
                } else {
                    error(hijo.linea(), "«" + campo + "» solo acepta nombres");
                }
            }
        } else {
            error(nodo.linea(), "«" + campo + "» debe ser un nombre o una lista de nombres");
        }
        return textos;
    }

    /** Tres números, como [10.5, 64, -3]. Devuelve null si falta o está mal. */
    public double[] posicion(String campo) {
        Nodo nodo = nodo(campo);
        return nodo == null ? null : posicion(campo, nodo);
    }

    public double[] posicion(String campo, Nodo nodo) {
        if (nodo.esLista() && nodo.lista().size() == 3 && nodo.lista().stream().allMatch(Nodo::esTexto)) {
            double[] numeros = nodo.lista().stream().mapToDouble(hijo -> numero(hijo.texto())).toArray();
            if (Arrays.stream(numeros).allMatch(Double::isFinite)) {
                return numeros;
            }
        }
        error(nodo.linea(), "«" + campo + "» debe tener tres números: [x, y, z]");
        return null;
    }

    /** Un mapa dentro de este, o null si falta. */
    public Campos dentro(String campo) {
        Nodo nodo = nodo(campo);
        return nodo == null ? null : new Campos(archivo, nodo, problemas);
    }

    /** Un mapa que está dentro de una lista de este archivo. */
    public Campos de(Nodo nodo) {
        return new Campos(archivo, nodo, problemas);
    }

    public Set<String> nombres() {
        return mapa.keySet();
    }

    /** Se llama al final: avisa de los campos que nadie leyó, que casi siempre son un error de dedo. */
    public void cerrar() {
        conocidos.add("nota");
        for (var par : mapa.entrySet()) {
            if (!conocidos.contains(par.getKey())) {
                error(par.getValue().linea(), "no conozco el campo «" + par.getKey() + "»"
                        + Parecidos.pista(par.getKey(), conocidos));
            }
        }
    }

    private static double numero(String texto) {
        try {
            return Double.parseDouble(texto);
        } catch (NumberFormatException error) {
            return Double.NaN;
        }
    }

    private static String corto(double valor) {
        return valor == Math.rint(valor) ? Long.toString((long) valor) : Double.toString(valor);
    }
}
