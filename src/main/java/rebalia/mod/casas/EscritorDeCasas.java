package rebalia.mod.casas;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import rebalia.mod.casas.Casa.Lugar;
import rebalia.mod.casas.Casa.Sitio;
import rebalia.mod.datos.Hoja;

/** Escribe una casa en su archivo de casas/, sin tocar las demás. */
public final class EscritorDeCasas {
    private EscritorDeCasas() {
    }

    /**
     * La casa como se ve ahora, con el nombre y el orden que tenía: así «casa_3_cama_1» sigue siendo la misma cama, y cada puesto
     * conserva el oficio que alguien le escribió.
     */
    public static Casa actualizar(Casa vieja, Casa ahora) {
        return new Casa(vieja.id(), vieja.archivo(), vieja.linea(), vieja.seLlama(), ahora.mundo(), ahora.caja(), enOrden(vieja.puertas(), ahora.puertas()),
                enOrden(vieja.camas(), ahora.camas()), enOrden(vieja.asientos(), ahora.asientos()), enOrden(vieja.puestos(), ahora.puestos()), ahora.pasillos());
    }

    private static List<Sitio> enOrden(List<Sitio> antes, List<Sitio> ahora) {
        List<Sitio> faltan = new ArrayList<>(ahora);
        List<Sitio> juntos = new ArrayList<>();
        for (Sitio uno : antes) {
            faltan.stream().filter(otro -> otro.en().es(uno.en())).findFirst().ifPresent(otro -> {
                faltan.remove(otro);
                juntos.add(new Sitio(otro.en(), otro.mira(), uno.de() == null ? otro.de() : uno.de()));
            });
        }
        juntos.addAll(faltan);
        return juntos;
    }

    public static void escribir(Hoja hoja, Casa casa) {
        if (hoja.texto("mundo").isEmpty()) {
            hoja.escribir(casa.mundo(), "mundo");
        }
        String id = casa.id();
        if (casa.seLlama() != null) {
            hoja.escribir(casa.seLlama(), id, "se_llama");
        }
        poner(hoja, id, "caja", casa.caja() == null ? "" : "[" + casa.caja().x1() + ", " + casa.caja().y1() + ", " + casa.caja().z1() + "], ["
                + casa.caja().x2() + ", " + casa.caja().y2() + ", " + casa.caja().z2() + "]");
        poner(hoja, id, "puertas", sitios(casa.puertas()));
        poner(hoja, id, "camas", sitios(casa.camas()));
        poner(hoja, id, "asientos", sitios(casa.asientos()));
        poner(hoja, id, "puestos", sitios(casa.puestos()));
        poner(hoja, id, "pasillos", casa.pasillos().stream()
                .map(pasillo -> pasillo.stream().map(EscritorDeCasas::lugar).collect(Collectors.joining(", ", "[", "]"))).collect(Collectors.joining(", ")));
    }

    private static void poner(Hoja hoja, String id, String campo, String lista) {
        if (lista.isEmpty()) {
            hoja.quitar(id, campo);
        } else {
            hoja.poner("[" + lista + "]", id, campo);
        }
    }

    private static String sitios(List<Sitio> sitios) {
        return sitios.stream().map(uno -> Float.isNaN(uno.mira()) && uno.de() == null ? lugar(uno.en()) : "{en: " + lugar(uno.en())
                + (Float.isNaN(uno.mira()) ? "" : ", mira: " + Math.round(uno.mira())) + (uno.de() == null ? "" : ", de: " + uno.de()) + "}")
                .collect(Collectors.joining(", "));
    }

    /** Quien está en el centro de un bloque se escribe con el bloque, que es más fácil de leer. */
    private static String lugar(Lugar uno) {
        boolean centro = uno.x() - Math.floor(uno.x()) == 0.5 && uno.z() - Math.floor(uno.z()) == 0.5;
        return "[" + numero(centro ? Math.floor(uno.x()) : uno.x()) + ", " + numero(uno.y()) + ", " + numero(centro ? Math.floor(uno.z()) : uno.z()) + "]";
    }

    private static String numero(double valor) {
        return valor == Math.rint(valor) ? Long.toString((long) valor) : String.format(Locale.ROOT, "%.2f", valor).replaceAll("0+$", "");
    }
}
