package rebalia.mod.dinero;

import java.util.ArrayList;
import java.util.List;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Ficha;
import rebalia.mod.datos.Problema;
import rebalia.mod.dialogo.Dialogo;
import rebalia.mod.dialogo.Menciones;

/** Lo que está bien escrito pero regala dinero, o no lleva a ningún lado. */
public final class RevisionDeTiendas {
    private RevisionDeTiendas() {
    }

    public static List<Problema> avisos(Datos datos) {
        List<Problema> avisos = new ArrayList<>();
        for (Tienda una : datos.tiendas().values()) {
            for (Renglon compra : una.compra()) {
                datos.tiendas().values().forEach(otra -> otra.vende().stream().filter(vende -> esLoMismo(vende, compra))
                        .filter(vende -> compra.precio() * vende.cantidad() > vende.precio() * compra.cantidad())
                        .forEach(vende -> avisos.add(new Problema(una.archivo(), compra.linea(),
                                "aquí se paga por «" + compra.objeto() + "» más de lo que cuesta en " + otra.archivo() + ", línea "
                                        + vende.linea() + ". Quien compre allá y venda aquí sacará dinero de la nada", false))));
            }
        }
        datos.fichas().values().forEach(ficha -> revisar(avisos, datos, ficha));
        return avisos;
    }

    private static boolean esLoMismo(Renglon vende, Renglon compra) {
        return compra.cualquiera() ? vende.id().equals(compra.id()) : vende.objeto().equals(compra.objeto());
    }

    private static void revisar(List<Problema> avisos, Datos datos, Ficha ficha) {
        Dialogo dialogo = ficha.dialogo();
        if (dialogo == null) {
            return;
        }
        String archivo = datos.archivoDelNpc(ficha.id());
        boolean abre = dialogo.menciones().de(Menciones.Tipo.TIENDA).anyMatch(una -> una.nombre().equals(LectorDeTienda.LA_SUYA));
        if (ficha.tienda() != null && dialogo.menciones().de(Menciones.Tipo.TIENDA).findAny().isEmpty()) {
            avisos.add(new Problema(archivo, 0, "tiene «tienda», pero también un diálogo, y al hacerle clic empieza el "
                    + "diálogo. Agrégale una opción con «hacer: [{abrir: tienda}]»", false));
        } else if (abre && ficha.tienda() == null) {
            avisos.add(new Problema(archivo, 0, "su diálogo usa «abrir: tienda» y no tiene ninguna. Escribe «tienda: "
                    + "nombre_de_la_tienda», o «tienda: cajero»", false));
        }
    }
}
