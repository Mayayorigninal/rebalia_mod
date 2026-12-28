package rebalia.mod.datos;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.apariencia.LectorDeApariencia;

/**
 * Quien llega a ocupar el lugar de un NPC muerto. Conserva todo lo que toca a su función: id, oficio, casa, tienda,
 * diálogo y premios ya cobrados. Lo que cambia es la persona, es decir, su nombre y su cara.
 */
public final class Relevo {
    private Relevo() {
    }

    /** @param texto lo que dice el archivo de quien murió. Se conservan sus comentarios y su orden */
    public static String escribir(String texto, Ficha quien, Datos datos, Catalogo catalogo, Random azar) {
        Set<String> nombres = new HashSet<>();
        datos.fichas().values().forEach(ficha -> nombres.add(ficha.nombre()));
        boolean mujer = quien.apariencia().mujer();
        var hoja = new Hoja(texto);
        hoja.escribir(Gente.alguien(mujer, azar, nombres::contains), "nombre");
        // Llega otra persona, con su propio modo de ser y sin conocer a nadie.
        hoja.quitar("caracter");
        hoja.quitar("valores");
        hoja.quitar("fe");
        hoja.quitar("devocion");
        hoja.quitar("lazos");
        Plantilla.vestir(hoja, quien.apariencia(), mujer, Plantilla.Ropa.DEL_OFICIO);
        // Lo que no está escrito sale del id, que es el mismo. Con otra semilla sale otra cara, y se deja escrita.
        Nodo suya = hoja.nodo("apariencia");
        var campos = new Campos("", suya == null ? new Nodo(Map.of(), 0) : suya, new ArrayList<Problema>()::add);
        Apariencia nueva = LectorDeApariencia.leer(catalogo, campos, quien.id() + "#" + azar.nextLong(), hoja.texto("agenda"));
        EscritorDeApariencia.escribir(hoja, nueva, catalogo);
        return hoja.texto();
    }
}
