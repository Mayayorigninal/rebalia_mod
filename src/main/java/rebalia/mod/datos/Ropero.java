package rebalia.mod.datos;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.apariencia.Dibujo;
import rebalia.mod.apariencia.Prenda;

/**
 * Lee prendas/: cada una es un dibujo «vestido.png» y, junto a él, un «vestido.yml» que dice cómo se llama y qué es. Sin el
 * segundo, el dibujo es ropa para todos.
 */
public final class Ropero {
    static final String CARPETA = "prendas";

    /** @param png su dibujo, ya revisado y con los brazos de cuatro píxeles, como se le manda a los jugadores */
    record Colgada(Prenda prenda, byte[] png) {
    }

    /** Lo que salió de un dibujo, para no volver a abrirlo mientras el archivo no cambie. */
    private record Visto(long cuando, long peso, byte[] png, String huella, boolean delgado) {
    }

    private static final Map<Path, Visto> VISTOS = new ConcurrentHashMap<>();

    private Ropero() {
    }

    /** El dibujo que le toca a ese .yml. */
    static String dibujoDe(String archivo) {
        return archivo.substring(0, archivo.lastIndexOf('.')) + ".png";
    }

    /** Los .yml que faltan: los de los dibujos que alguien dejó en la carpeta sin escribir nada. */
    static Set<String> sinDescribir(Path raiz, List<String> descritas) throws IOException {
        Set<String> faltan = new TreeSet<>();
        Path carpeta = raiz.resolve(CARPETA);
        if (Files.isDirectory(carpeta)) {
            try (Stream<Path> rutas = Files.walk(carpeta)) {
                rutas.filter(ruta -> ruta.toString().endsWith(".png") && Files.isRegularFile(ruta))
                        .map(ruta -> raiz.relativize(ruta).toString().replace('\\', '/').replaceFirst("\\.png$", ".yml"))
                        .filter(archivo -> !descritas.contains(archivo) && !descritas.contains(archivo.replaceFirst("\\.yml$", ".yaml")))
                        .forEach(faltan::add);
            }
        }
        return faltan;
    }

    /** Devuelve null si su dibujo falta o no sirve. */
    static Colgada leer(Path raiz, String archivo, Campos campos) {
        String id = Carpeta.nombreCorto(archivo);
        String nombre = campos.texto("nombre", id.replace('_', ' '));
        String escrito = campos.texto("tipo", Prenda.Tipo.ROPA.nombre());
        Prenda.Tipo tipo = Prenda.Tipo.conNombre(escrito);
        if (tipo == null) {
            campos.error(campos.linea("tipo"), "«tipo» debe ser «ropa», «pelo» o «skin», y dice «" + escrito + "»");
            tipo = Prenda.Tipo.ROPA;
        }
        String genero = campos.texto("genero", Prenda.TODOS);
        if (!Set.of("mujer", "hombre", Prenda.TODOS).contains(genero)) {
            campos.error(campos.linea("genero"), "«genero» debe ser «mujer», «hombre» o «todos»");
        }
        List<String> etiquetas = campos.textos("etiquetas");
        String autor = campos.texto("autor", "");
        campos.cerrar();
        if (!Archivos.NOMBRE.matcher(id).matches()) {
            campos.error(0, "el nombre del archivo solo puede llevar letras, números y _");
        }
        Path ruta = raiz.resolve(dibujoDe(archivo));
        try {
            Visto visto = ver(ruta);
            return new Colgada(new Prenda(id, archivo, nombre, tipo, genero, etiquetas, autor,
                    visto.huella, visto.delgado), visto.png);
        } catch (IllegalArgumentException noSirve) {
            campos.error(0, "su dibujo «" + dibujoDe(archivo) + "» no sirve: " + noSirve.getMessage());
        } catch (IOException noEsta) {
            campos.error(0, "falta su dibujo «" + dibujoDe(archivo) + "», una imagen de 64×64");
        }
        return null;
    }

    private static Visto ver(Path ruta) throws IOException {
        long cuando = Files.getLastModifiedTime(ruta).toMillis();
        long peso = Files.size(ruta);
        Visto visto = VISTOS.get(ruta);
        if (visto == null || visto.cuando != cuando || visto.peso != peso) {
            if (peso > Dibujo.PESO_MAXIMO) {
                throw new IllegalArgumentException("pesa demasiado para una imagen de 64×64");
            }
            Dibujo dibujo = Dibujo.leer(Files.readAllBytes(ruta));
            byte[] png = Dibujo.escribir(dibujo.pixeles());
            visto = new Visto(cuando, peso, png, UUID.nameUUIDFromBytes(png).toString().substring(0, 8), dibujo.delgado());
            VISTOS.put(ruta, visto);
        }
        return visto;
    }

    /** Las prendas por su id, y los dibujos por el nombre de su parte. */
    public record Prendas(Map<String, Prenda> todas, Map<String, byte[]> dibujos) {
        public static final Prendas NINGUNA = new Prendas(Map.of(), Map.of());

        static Prendas de(List<Colgada> colgadas, List<Problema> problemas) {
            Map<String, Prenda> todas = new TreeMap<>();
            Map<String, byte[]> dibujos = new TreeMap<>();
            for (Colgada una : colgadas) {
                Prenda otra = todas.putIfAbsent(una.prenda.id(), una.prenda);
                if (otra == null) {
                    dibujos.put(una.prenda.parte(), una.png);
                } else {
                    problemas.add(new Problema(una.prenda.archivo(), 0, "ya hay una prenda con ese nombre en " + otra.archivo()));
                }
            }
            return new Prendas(todas, dibujos);
        }

        Catalogo conLasDelMod(Catalogo incluido) {
            return todas.isEmpty() ? incluido : incluido.con(todas);
        }
    }
}
