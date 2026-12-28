package rebalia.mod.casas;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import rebalia.mod.casas.Casa.Lugar;
import rebalia.mod.casas.Casa.Sitio;
import rebalia.mod.datos.Campos;
import rebalia.mod.datos.Faena;
import rebalia.mod.datos.Nodo;

/** Lee un archivo de casas/: un mundo y, por cada casa, dónde están sus puertas y sus muebles. */
public final class LectorDeCasas {
    public static final String CARPETA = "casas";
    private static final Pattern NOMBRE = Pattern.compile("[\\p{L}\\d_]+");
    private static final Set<String> NO_SON_CASAS = Set.of("mundo", "nota");

    /** Lo que dice un archivo. */
    public record Leidas(String archivo, List<Casa> casas) {
    }

    private LectorDeCasas() {
    }

    public static Leidas leer(Campos campos) {
        String mundo = campos.texto("mundo", "minecraft:overworld");
        List<Casa> casas = new ArrayList<>();
        for (String id : campos.nombres()) {
            if (!NO_SON_CASAS.contains(id)) {
                if (!NOMBRE.matcher(id).matches()) {
                    campos.error(campos.linea(id), "la casa «" + id + "» solo puede llevar letras, números y _");
                }
                Campos suyos = campos.dentro(id);
                Casa casa = suyos == null ? null : casa(id, mundo, suyos);
                if (casa != null) {
                    casas.add(casa);
                }
            }
        }
        return new Leidas(campos.archivo(), List.copyOf(casas));
    }

    private static Casa casa(String id, String mundo, Campos campos) {
        String seLlama = campos.texto("se_llama", null);
        var casa = new Casa(id, campos.archivo(), campos.linea(), seLlama, mundo, caja(campos), sitios(campos, "puertas"), sitios(campos, "camas"),
                sitios(campos, "asientos"), sitios(campos, "puestos"), pasillos(campos));
        campos.cerrar();
        if (casa.muebles().values().stream().allMatch(List::isEmpty)) {
            campos.error(campos.linea(), "la casa «" + id + "» está vacía. Dile al menos dónde está su puerta, como «puertas: [[14, 64, 4]]»");
            return null;
        }
        return casa;
    }

    private static Casa.Caja caja(Campos campos) {
        Nodo nodo = campos.nodo("caja");
        if (nodo == null) {
            return null;
        }
        if (!nodo.esLista() || nodo.lista().size() != 2) {
            campos.error(nodo.linea(), "«caja» son dos esquinas: [[10, 63, 4], [18, 70, 12]]");
            return null;
        }
        double[] a = campos.posicion("caja", nodo.lista().getFirst());
        double[] b = campos.posicion("caja", nodo.lista().getLast());
        return a == null || b == null ? null : Casa.Caja.de(a, b);
    }

    private static List<Sitio> sitios(Campos campos, String cuales) {
        Nodo nodo = campos.nodo(cuales);
        if (nodo == null) {
            return List.of();
        }
        List<Sitio> sitios = new ArrayList<>();
        if (!nodo.esLista()) {
            campos.error(nodo.linea(), "«" + cuales + "» es una lista de posiciones, como [[11, 64, 10], [13, 64, 10]]");
            return List.of();
        }
        for (Nodo uno : nodo.lista()) {
            Sitio sitio = uno.esMapa() ? conDatos(campos.de(uno)) : sitio(campos.posicion(cuales, uno), Float.NaN, null);
            if (sitio != null) {
                sitios.add(sitio);
            }
        }
        return List.copyOf(sitios);
    }

    private static Sitio conDatos(Campos campos) {
        double[] en = campos.posicion("en");
        float mira = (float) campos.numero("mira", Double.NaN, -360, 360);
        String de = campos.texto("de", null);
        if (de != null && Faena.delOficio(de) == null) {
            campos.error(campos.linea("de"), "no conozco el oficio «" + de + "». Puede ser: " + String.join(", ", Faena.oficios()));
        }
        campos.cerrar();
        if (en == null && !campos.tiene("en")) {
            campos.error(campos.linea(), "falta «en: [x, y, z]»");
        }
        return sitio(en, mira, de);
    }

    private static Sitio sitio(double[] en, float mira, String de) {
        return en == null ? null : new Sitio(lugar(en), mira, de);
    }

    /** Con números enteros se entiende el bloque, y alguien se para en medio. */
    private static Lugar lugar(double[] en) {
        boolean esBloque = en[0] == Math.rint(en[0]) && en[2] == Math.rint(en[2]);
        return new Lugar(en[0] + (esBloque ? 0.5 : 0), en[1], en[2] + (esBloque ? 0.5 : 0));
    }

    private static List<List<Lugar>> pasillos(Campos campos) {
        Nodo nodo = campos.nodo("pasillos");
        if (nodo == null) {
            return List.of();
        }
        List<List<Lugar>> pasillos = new ArrayList<>();
        if (!nodo.esLista() || nodo.lista().stream().anyMatch(uno -> !uno.esLista() || uno.lista().size() < 2)) {
            campos.error(nodo.linea(), "«pasillos» es una lista, y cada pasillo son dos posiciones o más: [[[14, 64, 4], [14, 64, 8]]]");
            return List.of();
        }
        for (Nodo uno : nodo.lista()) {
            List<double[]> puntos = uno.lista().stream().map(punto -> campos.posicion("pasillos", punto)).filter(punto -> punto != null).toList();
            if (puntos.size() == uno.lista().size()) {
                pasillos.add(puntos.stream().map(LectorDeCasas::lugar).toList());
            }
        }
        return List.copyOf(pasillos);
    }
}
