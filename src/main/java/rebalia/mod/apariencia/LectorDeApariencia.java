package rebalia.mod.apariencia;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import rebalia.mod.datos.Campos;
import rebalia.mod.datos.Parecidos;
import rebalia.mod.datos.Semilla;

/**
 * Lee el campo «apariencia» de un NPC. Todo lo que falte se elige al azar a partir del id,
 * así que un archivo corto da siempre la misma persona.
 */
public final class LectorDeApariencia {
    private static final Set<String> ROPA_ESPECIAL = Set.of("bebe", "pequeno", "nino", "cultista", "ocioso");
    /** En el orden en que se dibujan, que es el de los peinados que vienen en el mod. */
    public static final String[] CAPAS = {"base", "atras", "flequillo", "frente", "extra"};
    // Café, miel, avellana, verde, azul y gris, con los más comunes repetidos.
    public static final int[] OJOS_NATURALES = {
        0x5a3a22, 0x6b442e, 0x3f2716, 0x7a4d2b, 0xb07a35, 0x8a8a45, 0x5f8a55, 0x5a8bb0, 0x7d8b96};

    /** Los colores de pelo que se pueden escribir por su nombre, de los más comunes a los menos. */
    public static final Map<String, Integer> PELO_NATURAL = new LinkedHashMap<>();

    static {
        PELO_NATURAL.put("castano_oscuro", 0x4a3020);
        PELO_NATURAL.put("negro", 0x25201f);
        PELO_NATURAL.put("castano", 0x6b4529);
        PELO_NATURAL.put("castano_claro", 0x94683f);
        PELO_NATURAL.put("rubio_oscuro", 0xb48a55);
        PELO_NATURAL.put("rubio", 0xdcb872);
        PELO_NATURAL.put("pelirrojo", 0xb5532a);
        PELO_NATURAL.put("rojizo", 0x85331d);
        PELO_NATURAL.put("gris", 0x9c9a96);
        PELO_NATURAL.put("blanco", 0xe4e2dc);
    }

    /** La que se pone mientras se corrige un error. */
    private static final String SIN_ROPA = "ropa/unisex/civil/0";

    private final Catalogo catalogo;
    private final Campos campos;
    private final Random azar;
    private final boolean mujer;

    private LectorDeApariencia(Catalogo catalogo, Campos campos, String id) {
        this.catalogo = catalogo;
        this.campos = campos;
        this.azar = Semilla.azar(id, 7);
        boolean porAzar = azar.nextBoolean();
        String genero = campos.texto("genero", porAzar ? "mujer" : "hombre");
        if (!genero.equals("mujer") && !genero.equals("hombre")) {
            campos.error(campos.linea("genero"), "«genero» debe ser «mujer» u «hombre»");
        }
        this.mujer = genero.equals("mujer");
    }

    /** @param oficio ropa que se usa si el archivo no dice cuál, o null */
    public static Apariencia leer(Catalogo catalogo, Campos campos, String id, String oficio) {
        var lector = new LectorDeApariencia(catalogo, campos, id);
        Apariencia apariencia = lector.leer(oficio);
        campos.cerrar();
        return apariencia;
    }

    private Apariencia leer(String oficio) {
        // El orden de las tiradas no debe cambiar: cada una decide un rasgo de los NPCs que ya existen.
        double estatura = campos.numero("estatura", redondear((mujer ? 0.96 : 1.0) + centrado() * 0.16), 0.5, 1.3);
        double ancho = campos.numero("ancho", redondear(1.0 + centrado() * 0.12), 0.7, 1.4);
        String brazos = campos.texto("brazos", mujer ? "delgados" : "normales");
        if (!brazos.equals("delgados") && !brazos.equals("normales")) {
            campos.error(campos.linea("brazos"), "«brazos» debe ser «delgados» o «normales»");
        }

        Campos piel = campos.dentro("piel");
        double pielOscura = Math.clamp(0.05 + azar.nextDouble() * 0.55, 0, 1);
        double pielRojiza = azar.nextDouble() * 0.4;
        String dibujoPiel = parte(piel, "dibujo", "piel/" + Catalogo.genero(mujer), azar.nextInt(5));
        if (piel != null) {
            pielOscura = piel.numero("oscuro", pielOscura, 0, 1);
            pielRojiza = piel.numero("rojizo", pielRojiza, 0, 1);
        }
        int colorPiel = color(piel, "color", catalogo.colorDePiel(pielOscura, pielRojiza), Map.of());
        if (piel != null) {
            piel.cerrar();
        }

        Campos ojos = campos.dentro("ojos");
        List<String> dibujosDeOjos = catalogo.en("ojos").stream().filter(o -> !o.equals("ojos/cerrados")
                && (!o.contains("_") || o.contains(Catalogo.genero(mujer)))).toList();
        String dibujoOjos = elegir(ojos, "ojos", dibujosDeOjos, azar.nextInt(1 << 16));
        int colorNatural = OJOS_NATURALES[azar.nextInt(OJOS_NATURALES.length)];
        int colorOjos = color(ojos, "color", colorNatural, Map.of());
        int colorIzquierdo = color(ojos, "color_izquierdo", colorOjos, Map.of());
        int alturaOjos = ojos == null ? 0 : (int) ojos.numero("altura", 0, -3, 2);
        if (ojos != null) {
            ojos.cerrar();
        }
        // Los dibujos de ojos sin género están hechos para mujer; en hombre van un píxel más arriba.
        if (!mujer && !dibujoOjos.contains("_")) {
            alturaOjos--;
        }

        String ropa = ropa(oficio);
        Campos pelo = campos.dentro("pelo");
        List<String> capas = pelo(pelo);
        int colorPelo = color(pelo, "color", peloNatural(), PELO_NATURAL);
        if (pelo != null) {
            pelo.cerrar();
        }
        var apariencia = new Apariencia(mujer, (float) estatura, (float) ancho, brazos.equals("delgados"),
                dibujoPiel, colorPiel, dibujoOjos, colorOjos, colorIzquierdo, alturaOjos, ropa, capas, colorPelo, andar(estatura, ropa));
        Prenda skin = campos.tiene("skin") ? propia(campos, "skin", Prenda.Tipo.SKIN) : null;
        if (skin == null) {
            return apariencia;
        }
        return apariencia.conSkin(skin.parte(), campos.tiene("brazos") ? apariencia.brazosDelgados() : skin.delgada());
    }

    /** La prenda del servidor que nombra ese campo, o null si no hay o es de otro tipo. */
    private Prenda propia(Campos grupo, String campo, Prenda.Tipo tipo) {
        String pedida = grupo.texto(campo, "");
        Prenda prenda = catalogo.propia(pedida);
        if (prenda == null) {
            List<String> hay = catalogo.propias().stream().filter(una -> una.tipo() == tipo).map(Prenda::comoSeEscribe).toList();
            grupo.error(grupo.linea(campo), "no hay ninguna prenda «" + pedida + "» en prendas/" + Parecidos.pista(pedida, hay));
        } else if (prenda.tipo() != tipo) {
            grupo.error(grupo.linea(campo), "«" + pedida + "» es de tipo «" + prenda.tipo().nombre() + "» y aquí va una de tipo «"
                    + tipo.nombre() + "»");
            return null;
        }
        return prenda;
    }

    private Andar andar(double estatura, String ropa) {
        String nombre = campos.texto("andar", null);
        Andar andar = nombre == null ? null : Andar.conNombre(nombre);
        if (nombre != null && andar == null) {
            campos.error(campos.linea("andar"), "nadie camina «" + nombre + "». Puede ser: "
                    + String.join(", ", Andar.nombres()) + Parecidos.pista(nombre, Andar.nombres()));
        }
        return andar != null ? andar : Andar.porSuCuerpo(estatura, ropa);
    }

    /** Entre -0.5 y 0.5, casi siempre cerca de 0. */
    private double centrado() {
        return (azar.nextDouble() + azar.nextDouble()) / 2 - 0.5;
    }

    private static double redondear(double valor) {
        return Math.round(valor * 1000) / 1000.0;
    }

    private static int color(Campos grupo, String campo, int siFalta, Map<String, Integer> nombrados) {
        return grupo == null ? siFalta : grupo.color(campo, siFalta, nombrados);
    }

    /** Un color entre dos vecinos de la lista, para que no haya dos castaños idénticos. */
    private int peloNatural() {
        List<Integer> colores = List.copyOf(PELO_NATURAL.values());
        // Los primeros de la lista son los más comunes.
        double lugar = azar.nextDouble() * azar.nextDouble() * (colores.size() - 1);
        int a = colores.get((int) lugar);
        int b = colores.get((int) lugar + 1);
        double parte = lugar - (int) lugar;
        int mezcla = 0;
        for (int bits = 0; bits <= 16; bits += 8) {
            int canalA = a >> bits & 0xff;
            int canalB = b >> bits & 0xff;
            mezcla |= (int) Math.round(canalA + (canalB - canalA) * parte) << bits;
        }
        return mezcla;
    }

    private String parte(Campos grupo, String campo, String carpeta, int porAzar) {
        String elegido = grupo == null ? null : grupo.texto(campo, null);
        String parte = carpeta + "/" + (elegido == null ? porAzar : elegido);
        if (catalogo.existe(parte)) {
            return parte;
        }
        List<String> hay = catalogo.en(carpeta);
        grupo.error(grupo.linea(campo), "no hay ninguna textura «" + parte + "». Hay: " + cortos(hay));
        return hay.getFirst();
    }

    private String elegir(Campos grupo, String carpeta, List<String> opciones, int porAzar) {
        if (grupo != null && grupo.tiene("dibujo")) {
            return parte(grupo, "dibujo", carpeta, 0);
        }
        return opciones.get(porAzar % opciones.size());
    }

    private String ropa(String oficio) {
        int tirada = azar.nextInt(1 << 16);
        String pedida = campos.texto("ropa", null);
        if (pedida != null) {
            for (String parte : new String[] {"ropa/" + pedida, "ropa/" + Catalogo.genero(mujer) + "/" + pedida,
                "ropa/unisex/" + pedida}) {
                if (catalogo.existe(parte)) {
                    return parte;
                }
            }
            if (Prenda.esPropia(pedida) || catalogo.propia(pedida) != null && !catalogo.oficios().contains(pedida)) {
                Prenda prenda = propia(campos, "ropa", Prenda.Tipo.ROPA);
                return prenda == null ? SIN_ROPA : prenda.parte();
            }
        }
        String clase = pedida != null ? pedida : oficio != null && catalogo.oficios().contains(oficio) ? oficio : null;
        List<String> opciones = new ArrayList<>();
        for (String una : clase != null ? List.of(clase) : catalogo.oficios()) {
            if (clase != null || !ROPA_ESPECIAL.contains(una)) {
                opciones.addAll(catalogo.en("ropa/" + Catalogo.genero(mujer) + "/" + una));
                opciones.addAll(catalogo.en("ropa/unisex/" + una));
            }
        }
        if (opciones.isEmpty()) {
            catalogo.conEtiqueta(Prenda.Tipo.ROPA, mujer, clase).forEach(una -> opciones.add(una.parte()));
        }
        if (opciones.isEmpty()) {
            Set<String> hay = new TreeSet<>(catalogo.oficios());
            catalogo.propias().stream().filter(una -> una.tipo() == Prenda.Tipo.ROPA).forEach(una -> hay.add(una.comoSeEscribe()));
            campos.error(campos.linea("ropa"), "no hay ropa «" + pedida + "»" + Parecidos.pista(pedida, hay));
            return SIN_ROPA;
        }
        return opciones.get(tirada % opciones.size());
    }

    private List<String> pelo(Campos pelo) {
        var peinados = catalogo.peinados(mujer);
        List<String> porAzar = peinados.get(azar.nextInt(peinados.size())).capas();
        if (pelo == null) {
            return porAzar;
        }
        if (pelo.tiene("peinado")) {
            String pedido = pelo.texto("peinado", "");
            for (String parte : new String[] {"peinado/" + pedido, "peinado/" + Catalogo.genero(mujer) + "/" + pedido,
                "peinado/unisex/" + pedido}) {
                if (catalogo.existe(parte)) {
                    return List.of(parte);
                }
            }
            if (Prenda.esPropia(pedido) || catalogo.propia(pedido) != null) {
                Prenda prenda = propia(pelo, "peinado", Prenda.Tipo.PELO);
                return prenda == null ? List.of() : List.of(prenda.parte());
            }
            if (!pedido.equals("ninguno")) {
                pelo.error(pelo.linea("peinado"), "no hay ningún peinado «" + pedido + "». Hay: "
                        + cortos(catalogo.en("peinado/" + Catalogo.genero(mujer))) + ", o «ninguno»");
            }
            return List.of();
        }
        List<String> capas = new ArrayList<>();
        for (String capa : CAPAS) {
            if (pelo.tiene(capa)) {
                capas.add(parte(pelo, capa, "pelo/" + capa, 0));
            }
        }
        return capas.isEmpty() ? porAzar : capas;
    }

    private static String cortos(List<String> partes) {
        return String.join(", ", partes.stream().map(parte -> parte.substring(parte.lastIndexOf('/') + 1)).toList());
    }
}
