package rebalia.mod.datos;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/** Interpreta cada tipo de archivo por separado, sin mirar los demás. */
final class Archivos {
    static final Pattern NOMBRE = Pattern.compile("[\\p{L}\\d_-]+");
    static final String MUNDO = "minecraft:overworld";

    /** Lo que dice un archivo de caminos/. */
    record Mapa(String archivo, Map<String, PuntoLeido> puntos, List<Calle> calles) {
    }

    record PuntoLeido(Punto punto, int linea) {
    }

    record Calle(List<String> puntos, int linea) {
    }

    /** Lo que dice un archivo de npcs/, antes de buscar sus lugares y su agenda. */
    record Npc(String archivo, String id, Nodo raiz) {
    }

    private Archivos() {
    }

    static Mapa mapa(String archivo, Nodo raiz, Consumer<Problema> problemas) {
        Campos campos = new Campos(archivo, raiz, problemas);
        String mundo = campos.texto("mundo", MUNDO);
        Map<String, PuntoLeido> puntos = new LinkedHashMap<>();
        Nodo lista = campos.nodo("puntos");
        if (lista != null && lista.esMapa()) {
            lista.mapa().forEach((nombre, nodo) -> {
                if (!NOMBRE.matcher(nombre).matches()) {
                    campos.error(nodo.linea(), "el punto «" + nombre + "» solo puede llevar letras, números y _");
                }
                Punto punto = punto(archivo, mundo, nombre, nodo, problemas);
                if (punto != null) {
                    puntos.put(nombre, new PuntoLeido(punto, nodo.linea()));
                }
            });
        } else if (lista != null) {
            campos.error(lista.linea(), "«puntos» lleva un nombre y una posición por línea, como «plaza: [0, 64, 0]»");
        }
        List<Calle> calles = new ArrayList<>();
        Nodo caminos = campos.nodo("caminos");
        if (caminos != null && caminos.esLista()) {
            for (Nodo calle : caminos.lista()) {
                if (calle.esLista() && calle.lista().size() > 1 && calle.lista().stream().allMatch(Nodo::esTexto)) {
                    calles.add(new Calle(calle.lista().stream().map(n -> n.texto().strip()).toList(), calle.linea()));
                } else {
                    campos.error(calle.linea(), "un camino es una lista de dos o más puntos, como «- [plaza, esquina]»");
                }
            }
        } else if (caminos != null) {
            campos.error(caminos.linea(), "«caminos» es una lista, con un camino por línea");
        }
        campos.cerrar();
        return new Mapa(archivo, puntos, calles);
    }

    private static Punto punto(String archivo, String mundo, String nombre, Nodo nodo, Consumer<Problema> problemas) {
        if (nodo.esLista()) {
            double[] en = new Campos(archivo, new Nodo(Map.of(), nodo.linea()), problemas).posicion(nombre, nodo);
            return en == null ? null : new Punto(nombre, mundo, en[0], en[1], en[2], Float.NaN, 0, false);
        }
        Campos campos = new Campos(archivo, nodo, problemas);
        double[] en = campos.posicion("en");
        float mira = (float) campos.numero("mira", Double.NaN, -360, 360);
        double radio = campos.numero("radio", 0, 0, 64);
        boolean estrecho = campos.siNo("estrecho", false);
        boolean techo = campos.siNo("techo", false);
        String seLlama = campos.texto("se_llama", null);
        campos.cerrar();
        if (en == null) {
            if (nodo.esMapa() && !campos.tiene("en")) {
                campos.error(nodo.linea(), "al punto «" + nombre + "» le falta «en: [x, y, z]»");
            }
            return null;
        }
        return new Punto(nombre, mundo, en[0], en[1], en[2], mira, radio, estrecho, techo, seLlama);
    }
}
