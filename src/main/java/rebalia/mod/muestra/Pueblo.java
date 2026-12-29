package rebalia.mod.muestra;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import rebalia.mod.entidad.Terreno;

/**
 * Construye un pueblo inventado de 101×101 bloques y anota sus caminos, para probar el mod sin tener
 * que hacer una ciudad primero. El plano es una cuadrícula de lotes con calles de tres bloques.
 */
final class Pueblo {
    private static final int PASO = Lote.LADO + 3;
    private static final int CALLES = 8;
    private static final int MITAD = CALLES * PASO / 2 - PASO / 2;
    static final int RADIO = MITAD + 1;
    private static final int ALTO = 14;

    /**
     * El plano visto desde arriba, con el norte arriba. C casa, F fuente, Q parque, M mercado, T taberna, G granja,
     * E estanque, D corral, H herrería, P panadería, O carpintería, L biblioteca, W templo, K cuartel.
     */
    private static final String[] PLANO = {
        "CGCCCGC",
        "CCHCPCC",
        "GCMQTCE",
        "CLQFQWC",
        "ECTQMCG",
        "CCOCKCC",
        "CGCCCDC"
    };

    private final ServerLevel nivel;
    private final BlockPos centro;
    private final Edificios edificios;
    private final StringJoiner puntos = new StringJoiner("\n");
    private final StringJoiner caminos = new StringJoiner("\n");
    private final List<String>[][] frentes = nuevosFrentes();

    /** Los nombres de los puntos que usan los habitantes. */
    final Lugares lugares = new Lugares();

    /** Dónde vive, trabaja y pasea la gente. */
    static final class Lugares {
        final List<String> casas = new ArrayList<>();
        final List<String> comedores = new ArrayList<>();
        final List<String> paseos = new ArrayList<>();
        final List<String> rondas = new ArrayList<>();
        final List<String> bancas = new ArrayList<>();
        final List<Trabajo> trabajos = new ArrayList<>();
    }

    /** Un puesto de trabajo y cuántas personas caben en él. */
    record Trabajo(String oficio, String lugar, int cupo) {
    }

    Pueblo(ServerLevel nivel, BlockPos centro) {
        this.nivel = nivel;
        this.centro = centro;
        this.edificios = new Edificios(RandomSource.create(7));
    }

    @SuppressWarnings("unchecked")
    private static List<String>[][] nuevosFrentes() {
        // Dos por cruce: la cuadra que sale al este y la que sale al sur.
        List<String>[][] frentes = new List[CALLES * CALLES][2];
        for (List<String>[] cruce : frentes) {
            cruce[0] = new ArrayList<>();
            cruce[1] = new ArrayList<>();
        }
        return frentes;
    }

    void construir() {
        preparar();
        for (int j = 0; j < PLANO.length; j++) {
            for (int i = 0; i < PLANO.length; i++) {
                lote(i, j, PLANO[j].charAt(i));
            }
        }
        calles();
    }

    private void preparar() {
        for (BlockPos lugar : BlockPos.betweenClosed(centro.offset(-RADIO, -1, -RADIO), centro.offset(RADIO, ALTO, RADIO))) {
            Block bloque = lugar.getY() >= centro.getY() ? Blocks.AIR
                    : esCalle(lugar.getX() - centro.getX()) || esCalle(lugar.getZ() - centro.getZ()) ? Blocks.DIRT_PATH
                    : Blocks.GRASS_BLOCK;
            nivel.setBlock(lugar, bloque.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        }
    }

    private static boolean esCalle(int distancia) {
        int resto = Math.floorMod(distancia + MITAD + 1, PASO);
        return resto <= 2;
    }

    /** Cada lote da la cara a la calle que lo acerca al centro. */
    private static Rotation giro(int i, int j) {
        int x = 3 - i;
        int z = 3 - j;
        if (Math.abs(x) > Math.abs(z)) {
            return x > 0 ? Rotation.CLOCKWISE_90 : Rotation.COUNTERCLOCKWISE_90;
        }
        return z > 0 ? Rotation.CLOCKWISE_180 : Rotation.NONE;
    }

    private void lote(int i, int j, char tipo) {
        Rotation giro = giro(i, j);
        Lote lote = new Lote(nivel, centro.offset((i - 3) * PASO, 0, (j - 3) * PASO), giro);
        String id = i + "_" + j;
        String frente = "frente_" + id;
        // La mitad de la calle queda dos bloques afuera del lote.
        punto(lote, frente, 5, -2, "");
        switch (giro) {
            case NONE -> frentes[i * CALLES + j][0].add(frente);
            case CLOCKWISE_180 -> frentes[i * CALLES + j + 1][0].add(frente);
            case COUNTERCLOCKWISE_90 -> frentes[i * CALLES + j][1].add(frente);
            case CLOCKWISE_90 -> frentes[(i + 1) * CALLES + j][1].add(frente);
        }
        switch (tipo) {
            case 'C' -> casa(lote, id, frente);
            case 'T' -> taberna(lote, id, frente);
            case 'M' -> mercado(lote, id, frente);
            case 'Q' -> parque(lote, id, frente);
            case 'G' -> granja(lote, id, frente);
            case 'E' -> estanque(lote, id, frente);
            case 'F' -> {
                edificios.fuente(lote);
                lugares.paseos.add(frente);
            }
            case 'D' -> {
                edificios.corral(lote);
                interior(lote, "corral", frente, 0, 5, 5, "radio: 2.5", "pastor", 2);
            }
            case 'L' -> {
                edificios.biblioteca(lote);
                interior(lote, "biblioteca", frente, 2, 5, 5, "radio: 1.8", "bibliotecario", 3);
            }
            case 'K' -> {
                edificios.cuartel(lote);
                interior(lote, "cuartel", frente, 2, 5, 5, "radio: 1.5", "armero", 2);
            }
            case 'W' -> {
                edificios.templo(lote);
                interior(lote, "templo", frente, 2, 5, 7, mirando(lote, Direction.NORTH) + ", se_llama: el templo, sirve_para: [fe, tranquilidad]", "clerigo", 1);
            }
            case 'H' -> taller(lote, "herreria", frente, "herrero", Blocks.STONE_BRICKS, Blocks.DEEPSLATE_TILES,
                    Blocks.ANVIL, Blocks.BLAST_FURNACE, Blocks.LAVA_CAULDRON, Blocks.GRINDSTONE);
            case 'P' -> taller(lote, "panaderia", frente, "panadero", Blocks.POLISHED_GRANITE, Blocks.BRICKS,
                    Blocks.SMOKER, Blocks.FURNACE, Blocks.HAY_BLOCK, Blocks.CRAFTING_TABLE);
            case 'O' -> taller(lote, "carpinteria", frente, "carpintero", Blocks.OAK_PLANKS, Blocks.SPRUCE_PLANKS,
                    Blocks.CRAFTING_TABLE, Blocks.STONECUTTER, Blocks.OAK_LOG, Blocks.CARTOGRAPHY_TABLE);
            default -> throw new IllegalStateException("El plano tiene una letra sin edificio: " + tipo);
        }
        lote.unir();
    }

    private void casa(Lote lote, String id, String frente) {
        edificios.casa(lote);
        String casa = "casa_" + id;
        entrada(lote, casa, frente);
        punto(lote, casa + "_mesa_1", 3, 5, "");
        punto(lote, casa + "_mesa_2", 7, 5, "");
        punto(lote, casa + "_cama_1", 3, 6, "");
        punto(lote, casa + "_cama_2", 7, 6, "");
        camino(casa, casa + "_mesa_1", casa + "_cama_1");
        camino(casa, casa + "_mesa_2", casa + "_cama_2");
        lugares.casas.add(casa);
    }

    /** La puerta en (5, 2) y el centro del cuarto, que se llama como el edificio. */
    private void entrada(Lote lote, String edificio, String frente) {
        entrada(lote, edificio, frente, "");
    }

    private void entrada(Lote lote, String edificio, String frente, String extras) {
        punto(lote, edificio + "_puerta", 5, 2, "estrecho: sí");
        punto(lote, edificio, 5, 5, extras);
        camino(frente, edificio + "_puerta", edificio);
    }

    private void taberna(Lote lote, String id, String frente) {
        edificios.taberna(lote);
        String taberna = "taberna_" + id;
        entrada(lote, taberna, frente, "se_llama: la taberna, sirve_para: compania");
        punto(lote, taberna + "_barra", 5, 7, mirando(lote, Direction.NORTH));
        punto(lote, taberna + "_mesa_1", 3, 5, "");
        punto(lote, taberna + "_mesa_2", 7, 5, "");
        camino(taberna, taberna + "_barra");
        camino(taberna, taberna + "_mesa_1");
        camino(taberna, taberna + "_mesa_2");
        lugares.comedores.add(taberna + "_mesa_1");
        lugares.comedores.add(taberna + "_mesa_2");
        lugares.trabajos.add(new Trabajo("tabernero", taberna + "_barra", 1));
    }

    private void mercado(Lote lote, String id, String frente) {
        boolean rojo = lugares.trabajos.stream().noneMatch(t -> t.oficio().equals("comerciante"));
        edificios.mercado(lote, rojo ? Blocks.RED_WOOL : Blocks.BLUE_WOOL, Blocks.WHITE_WOOL);
        String pasillo = "mercado_" + id;
        punto(lote, pasillo, 5, 3, "se_llama: el mercado, sirve_para: [novedad, compania]");
        camino(frente, pasillo);
        for (int[] puesto : new int[][] {{3, 2}, {7, 8}}) {
            for (int x : puesto) {
                String lugar = "puesto_" + id + "_" + x;
                punto(lote, lugar, x, 3, mirando(lote, Direction.NORTH));
                lugares.trabajos.add(new Trabajo("comerciante", lugar, 1));
            }
            camino(pasillo, "puesto_" + id + "_" + puesto[0], "puesto_" + id + "_" + puesto[1]);
        }
        punto(lote, pasillo + "_fondo", 5, 8, "");
        punto(lote, pasillo + "_banca", 5, 7, "");
        camino(pasillo, pasillo + "_banca", pasillo + "_fondo");
        lugares.comedores.add(pasillo + "_fondo");
        lugares.paseos.add(frente);
    }

    private void parque(Lote lote, String id, String frente) {
        edificios.parque(lote);
        String parque = "parque_" + id;
        punto(lote, parque, 5, 5, "se_llama: el parque, sirve_para: [tranquilidad, familia]");
        punto(lote, parque + "_banca_1", 7, 3, "");
        punto(lote, parque + "_banca_2", 3, 6, "");
        punto(lote, parque + "_entrada", 5, 3, "");
        camino(frente, parque + "_entrada", parque);
        camino(parque + "_entrada", parque + "_banca_1");
        camino(parque, parque + "_banca_2");
        lugares.paseos.add(parque);
        lugares.bancas.add(parque + "_banca_1");
        lugares.bancas.add(parque + "_banca_2");
    }

    private void granja(Lote lote, String id, String frente) {
        edificios.granja(lote);
        String anterior = frente;
        for (int i = 1; i <= 3; i++) {
            String surco = "granja_" + id + "_" + i;
            punto(lote, surco, 5, i * 2, mirando(lote, i % 2 == 0 ? Direction.EAST : Direction.WEST));
            camino(anterior, surco);
            lugares.trabajos.add(new Trabajo("granjero", surco, 1));
            anterior = surco;
        }
    }

    private void estanque(Lote lote, String id, String frente) {
        edificios.estanque(lote);
        String orilla = "orilla_" + id;
        punto(lote, orilla, 5, 1, mirando(lote, Direction.SOUTH) + ", se_llama: el mirador, sirve_para: tranquilidad");
        camino(frente, orilla);
        lugares.trabajos.add(new Trabajo("pescador", orilla, 1));
        for (int lado : new int[] {1, 9}) {
            Direction agua = lado == 1 ? Direction.EAST : Direction.WEST;
            String esquina = orilla + "_" + lado;
            punto(lote, esquina, lado, 1, "");
            punto(lote, esquina + "_a", lado, 4, mirando(lote, agua));
            punto(lote, esquina + "_b", lado, 6, mirando(lote, agua));
            camino(orilla, esquina, esquina + "_a", esquina + "_b");
            lugares.trabajos.add(new Trabajo("pescador", esquina + "_a", 1));
            lugares.trabajos.add(new Trabajo("pescador", esquina + "_b", 1));
        }
        lugares.paseos.add(frente);
    }

    private void taller(Lote lote, String nombre, String frente, String oficio, Block suelo, Block techo,
                        Block... herramientas) {
        edificios.taller(lote, suelo, techo, herramientas);
        interior(lote, nombre, frente, -1, 5, 5, "radio: 1.8", oficio, 3);
    }

    /** Un edificio con un solo lugar de trabajo. La puerta puede faltar (-1). */
    private void interior(Lote lote, String nombre, String frente, int puerta, int x, int z, String extras,
                          String oficio, int cupo) {
        punto(lote, nombre, x, z, extras);
        if (puerta >= 0) {
            punto(lote, nombre + "_puerta", 5, puerta, "estrecho: sí");
            camino(frente, nombre + "_puerta", nombre);
        } else {
            camino(frente, nombre);
        }
        lugares.trabajos.add(new Trabajo(oficio, nombre, cupo));
    }

    private void calles() {
        for (int i = 0; i < CALLES; i++) {
            for (int j = 0; j < CALLES; j++) {
                String cruce = cruce(i, j);
                anotar(cruce, centro.getX() + i * PASO - MITAD + 0.5, centro.getZ() + j * PASO - MITAD + 0.5, "");
                if (i % 7 == 0 || j % 7 == 0) {
                    lugares.rondas.add(cruce);
                } else if (i >= 2 && i <= 5 && j >= 2 && j <= 5) {
                    lugares.paseos.add(cruce);
                }
                if (i + 1 < CALLES) {
                    cuadra(cruce, frentes[i * CALLES + j][0], cruce(i + 1, j));
                }
                if (j + 1 < CALLES) {
                    cuadra(cruce, frentes[i * CALLES + j][1], cruce(i, j + 1));
                }
            }
        }
    }

    private void cuadra(String desde, List<String> enMedio, String hasta) {
        List<String> todos = new ArrayList<>(enMedio);
        todos.addFirst(desde);
        todos.add(hasta);
        camino(todos.toArray(String[]::new));
    }

    private static String cruce(int i, int j) {
        return "cruce_" + i + "_" + j;
    }

    private static String mirando(Lote lote, Direction direccion) {
        return "mira: " + lote.mira(direccion);
    }

    private void punto(Lote lote, String nombre, int x, int z, String extras) {
        BlockPos lugar = lote.en(x, 0, z);
        anotar(nombre, lugar.getX() + 0.5, lugar.getZ() + 0.5, extras);
    }

    private void anotar(String nombre, double x, double z, String extras) {
        String en = String.format(Locale.ROOT, "[%.1f, %d, %.1f]", x, centro.getY(), z);
        extras = Terreno.hayTecho(nivel, x, centro.getY(), z) ? extras + (extras.isEmpty() ? "" : ", ") + "techo: sí" : extras;
        puntos.add("  " + nombre + ": " + (extras.isEmpty() ? en : "{en: " + en + ", " + extras + "}"));
    }

    private void camino(String... nombres) {
        caminos.add("  - [" + String.join(", ", nombres) + "]");
    }

    /** El archivo de caminos del pueblo ya construido. */
    String mapa() {
        return "# Lo escribió «/rebalia prueba poblado».\nmundo: " + nivel.dimension().location()
                + "\npuntos:\n" + puntos + "\ncaminos:\n" + caminos + "\n";
    }
}
