package rebalia.mod.datos;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Lo que hace alguien mientras trabaja. Cada una es una animación de assets/rebalia_mod/animaciones/npc.json, que también
 * dice qué suena y qué salta. El orden no debe cambiar: viaja por la red como número.
 */
public enum Faena {
    /** La de siempre, para un oficio sin una propia. */
    MANOS("trabajando", null),
    MARTILLAR("en la forja", "minecraft:mace", "herrero", "armero", "espadero"),
    CLAVAR("clavando", "minecraft:iron_axe", "albanil"),
    AMASAR("amasando", null, "panadero"),
    MEZCLAR("cocinando", "minecraft:wooden_shovel"),
    CORTAR("cortando", "minecraft:iron_sword", "carnicero", "peletero", "flechero"),
    COSECHAR("en la cosecha", "minecraft:iron_hoe", "granjero"),
    PICAR("picando piedra", "minecraft:iron_pickaxe", "minero"),
    BARRER("barriendo", "minecraft:brush"),
    PESCAR("pescando", "minecraft:fishing_rod", "pescador"),
    LEER("leyendo", "minecraft:book", "bibliotecario", "clerigo"),
    ESCRIBIR("escribiendo", "minecraft:feather", "cartografo"),
    ATENDER("atendiendo", null),
    VIGILAR("vigilando", null, "guardia", "arquero");

    private static final Faena[] TODAS = values();

    private final String haciendo;
    private final String herramienta;
    private final List<String> ropa;

    Faena(String haciendo, String herramienta, String... ropa) {
        this.haciendo = haciendo;
        this.herramienta = herramienta;
        this.ropa = List.of(ropa);
    }

    /** Como se escribe en los archivos. */
    public String nombre() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Lo que se lee bajo su nombre. */
    public String haciendo() {
        return haciendo;
    }

    /** Lo que lleva en la mano si nadie dice otra cosa, o null. */
    public String herramienta() {
        return herramienta;
    }

    public static Faena conNombre(String nombre) {
        return Arrays.stream(TODAS).filter(una -> una.nombre().equals(nombre)).findFirst().orElse(null);
    }

    public static Faena conNumero(int numero) {
        return numero >= 0 && numero < TODAS.length ? TODAS[numero] : MANOS;
    }

    /** La que corresponde a su ropa, como «ropa/unisex/herrero/2». */
    public static Faena conRopa(String prenda) {
        return conAlguna(List.of(prenda.split("/")));
    }

    /** La del primer oficio que esté en esa lista, como las etiquetas de una prenda. */
    static Faena conAlguna(List<String> partes) {
        return Arrays.stream(TODAS).filter(una -> una.ropa.stream().anyMatch(partes::contains)).findFirst().orElse(MANOS);
    }

    /** La de un oficio, como «panadero», o la que se llame así, como «mezclar». Null si no existe. */
    public static Faena delOficio(String oficio) {
        Faena una = conNombre(oficio);
        return una != null ? una : Arrays.stream(TODAS).filter(otra -> otra.ropa.contains(oficio)).findFirst().orElse(null);
    }

    /** Los oficios que se conocen, y las faenas que no son de ninguno. */
    public static List<String> oficios() {
        return Arrays.stream(TODAS).flatMap(una -> una.ropa.isEmpty() ? Stream.of(una.nombre()) : una.ropa.stream()).toList();
    }

    public static List<String> nombres() {
        return Arrays.stream(TODAS).map(Faena::nombre).toList();
    }
}
