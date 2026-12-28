package rebalia.mod.datos;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.apariencia.Prenda;

/**
 * Saca muchos NPCs de uno solo: hacen y dicen lo mismo, pero cada quien tiene su nombre, su cara y su casa.
 *
 * <p>La casa se busca por los nombres de los lugares. Si el original duerme en «casa_3_cama_1» y come en «casa_3_mesa_1»,
 * al siguiente le toca otra cama que se llame igual salvo por los números, como «casa_4_cama_1», y su mesa «casa_4_mesa_1».
 */
public final class Plantilla {
    private static final Pattern NUMERO = Pattern.compile("\\d+");
    /** Con menos de esto es un niño, y conviene que todos los que salgan también lo sean. */
    private static final double NINO = 0.8;

    /** Qué tanto se parece la ropa de todos. */
    public enum Ropa {
        /** Exactamente la misma. */
        IGUAL,
        /** Otra del mismo oficio. */
        DEL_OFICIO,
        CUALQUIERA
    }

    /** @param mezclados si hay mujeres y hombres, o todos del género del original */
    public record Pedido(int cuantos, Ropa ropa, boolean mezclados) {
    }

    /**
     * @param archivos lo que dice cada archivo nuevo
     * @param sinCama  cuántos no encontraron una cama libre y duermen donde el original
     */
    public record Sacados(Map<String, String> archivos, List<String> nombres, int sinCama) {
    }

    /** Los números que lleva el nombre de un lugar, y lo demás. */
    private record Partido(String forma, List<String> numeros) {
        static Partido de(String lugar) {
            return new Partido(NUMERO.matcher(lugar).replaceAll("#"),
                    NUMERO.matcher(lugar).results().map(MatchResult::group).toList());
        }

        String con(List<String> otros) {
            Matcher huecos = Pattern.compile("#").matcher(forma);
            var lugar = new StringBuilder();
            for (int i = 0; huecos.find(); i++) {
                huecos.appendReplacement(lugar, otros.get(i));
            }
            return huecos.appendTail(lugar).toString();
        }
    }

    private final String archivo;
    private final String texto;
    private final Datos datos;
    private final Ficha original;
    private final Random azar;
    private final Set<String> camasUsadas = new HashSet<>();

    /** @throws IllegalArgumentException si ese archivo no es de un NPC que esté en uso */
    public Plantilla(String archivo, String texto, Datos datos, Random azar) {
        this.archivo = archivo;
        this.texto = texto;
        this.datos = datos;
        this.azar = azar;
        this.original = datos.archivos().get(archivo) instanceof Archivos.Npc npc ? datos.fichas().get(npc.id()) : null;
        if (original == null) {
            throw new IllegalArgumentException("«" + archivo + "» no es un NPC, o está mal escrito");
        }
        datos.fichas().values().forEach(ficha -> camas(ficha).forEach(camasUsadas::add));
    }

    private static Stream<String> camas(Ficha ficha) {
        return ficha.todosLosPasos().filter(paso -> paso.actividad() == Actividad.DORMIR).flatMap(paso -> paso.puntos().stream()).distinct();
    }

    public Sacados sacar(Pedido pedido) {
        String carpeta = archivo.substring(0, archivo.lastIndexOf('/') + 1);
        Set<String> nombres = new HashSet<>();
        datos.fichas().values().forEach(ficha -> nombres.add(ficha.nombre()));
        Set<String> ids = new HashSet<>(datos.fichas().keySet());
        datos.archivos().keySet().stream().filter(uno -> uno.startsWith("npcs/")).map(Carpeta::nombreCorto).forEach(ids::add);

        String cama = camas(original).findFirst().orElse(null);
        boolean porCasa = !new Hoja(texto).texto("vive").isEmpty();
        // Quien dice en qué casa vive no necesita cama propia: basta con una casa donde quepa.
        List<String> casas = !porCasa ? List.of() : datos.casas().conCupo().stream().flatMap(casa ->
                Collections.nCopies(casa.cupo() - datos.casas().vivenEn(casa.id()).size(), casa.id()).stream()).toList();
        List<String> camas = porCasa || cama == null ? List.of() : camasComo(cama);
        Map<String, String> archivos = new LinkedHashMap<>();
        List<String> nuevos = new ArrayList<>();
        boolean mujer = original.apariencia().mujer();
        for (int i = 0; i < pedido.cuantos; i++) {
            boolean suGenero = pedido.mezclados ? azar.nextBoolean() : mujer;
            String nombre = Gente.alguien(suGenero, azar, nombres::contains);
            nombres.add(nombre);
            nuevos.add(nombre);
            String id = Nombres.id(nombre, ids::contains);
            ids.add(id);
            var hoja = new Hoja(texto);
            hoja.quitar("id");
            hoja.escribir(nombre, "nombre");
            vestir(hoja, original.apariencia(), suGenero, pedido.ropa);
            if (i < casas.size()) {
                hoja.escribir(casas.get(i), "vive");
            }
            if (i < camas.size()) {
                mudar(hoja, Partido.de(cama), Partido.de(camas.get(i)));
            }
            archivos.put(carpeta + id + ".yml", hoja.texto());
        }
        return new Sacados(archivos, nuevos, cama == null ? 0 : Math.max(0, pedido.cuantos - camas.size() - casas.size()));
    }

    // ---- Cómo se ve ----

    /** De la apariencia del original se quita lo que lo hace único. Lo que falta sale al azar del id de cada quien. */
    static void vestir(Hoja hoja, Apariencia suya, boolean mujer, Ropa ropa) {
        boolean esNino = suya.estatura() < NINO;
        String estatura = hoja.texto("apariencia", "estatura");
        String andar = hoja.texto("apariencia", "andar");
        String pelo = andar.equals("anciano") ? hoja.texto("apariencia", "pelo", "color") : "";
        hoja.quitar("apariencia");
        hoja.escribir(Catalogo.genero(mujer), "apariencia", "genero");
        ponerSiHay(hoja, esNino ? estatura : "", "apariencia", "estatura");
        ponerSiHay(hoja, andar, "apariencia", "andar");
        ponerSiHay(hoja, pelo, "apariencia", "pelo", "color");
        if (ropa == Ropa.CUALQUIERA) {
            return;
        }
        if (Prenda.esPropia(suya.piel())) {
            ponerSiHay(hoja, ropa == Ropa.IGUAL ? Prenda.PROPIA + Prenda.id(suya.piel()) : "", "apariencia", "skin");
        } else if (Prenda.esPropia(suya.ropa())) {
            hoja.escribir(Prenda.PROPIA + Prenda.id(suya.ropa()), "apariencia", "ropa");
        } else {
            String[] partes = suya.ropa().split("/");
            // La de un género no siempre existe para el otro.
            boolean leQueda = partes[1].equals("unisex") || partes[1].equals(Catalogo.genero(mujer));
            hoja.escribir(ropa == Ropa.IGUAL && leQueda ? suya.ropa().substring("ropa/".length()) : partes[2], "apariencia", "ropa");
        }
    }

    private static void ponerSiHay(Hoja hoja, String valor, Object... ruta) {
        if (!valor.isEmpty()) {
            hoja.escribir(valor, ruta);
        }
    }

    // ---- Dónde vive ----

    /** Las camas libres que se llaman como esa salvo por los números, primero las de números más chicos. */
    private List<String> camasComo(String cama) {
        String forma = Partido.de(cama).forma;
        Comparator<String> porNumero = Comparator.comparing((String lugar) -> Partido.de(lugar).numeros, (a, b) -> {
            for (int i = 0; i < a.size(); i++) {
                int cual = Integer.compare(a.get(i).length(), b.get(i).length());
                cual = cual != 0 ? cual : a.get(i).compareTo(b.get(i));
                if (cual != 0) {
                    return cual;
                }
            }
            return 0;
        });
        String mundo = datos.caminos().punto(cama).mundo();
        return datos.caminos().puntos().stream().filter(punto -> punto.mundo().equals(mundo)).map(Punto::nombre)
                .filter(lugar -> Partido.de(lugar).forma.equals(forma)).filter(lugar -> !camasUsadas.contains(lugar))
                .sorted(porNumero).toList();
    }

    private void mudar(Hoja hoja, Partido de, Partido a) {
        for (String campo : new String[] {"lugares", "agenda"}) {
            mudar(hoja, hoja.nodo(campo), de.numeros, a.numeros, campo);
        }
    }

    private void mudar(Hoja hoja, Nodo nodo, List<String> de, List<String> a, Object... ruta) {
        if (nodo == null) {
            return;
        }
        if (nodo.esMapa()) {
            nodo.mapa().forEach((clave, uno) -> mudar(hoja, uno, de, a, mas(ruta, clave)));
        } else if (nodo.esLista()) {
            for (int i = 0; i < nodo.lista().size(); i++) {
                mudar(hoja, nodo.lista().get(i), de, a, mas(ruta, i));
            }
        } else if (nodo.esTexto() && datos.caminos().punto(nodo.texto()) != null) {
            String otro = vecino(Partido.de(nodo.texto()), de, a);
            if (otro != null) {
                hoja.escribir(otro, ruta);
            }
        }
    }

    /** El lugar parecido que le toca en la casa nueva, o null si se queda con el mismo. */
    private String vecino(Partido lugar, List<String> de, List<String> a) {
        // Primero se cambian todos los números que coinciden; si ese lugar no existe, solo los de la casa.
        for (int cuantos = Math.min(lugar.numeros.size(), de.size()); cuantos > 0; cuantos--) {
            List<String> numeros = new ArrayList<>(lugar.numeros);
            for (int i = 0; i < cuantos && numeros.get(i).equals(de.get(i)); i++) {
                numeros.set(i, a.get(i));
            }
            String otro = lugar.con(numeros);
            if (!numeros.equals(lugar.numeros) && datos.caminos().punto(otro) != null) {
                return otro;
            }
        }
        return null;
    }

    private static Object[] mas(Object[] ruta, Object otra) {
        return Stream.concat(Stream.of(ruta), Stream.of(otra)).toArray();
    }
}
