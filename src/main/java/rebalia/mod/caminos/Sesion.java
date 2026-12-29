package rebalia.mod.caminos;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import rebalia.mod.datos.Caminos;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Ficha;
import rebalia.mod.datos.HojaDeCaminos;
import rebalia.mod.datos.Problema;
import rebalia.mod.datos.Punto;
import rebalia.mod.entidad.Terreno;
import rebalia.mod.poblacion.Archivador;
import rebalia.mod.poblacion.Poblacion;

/**
 * Alguien marcando caminos dentro del juego. Cada cambio queda escrito en caminos/ y los NPCs lo usan
 * en ese momento. Lo que no se puede hacer se avisa con un {@link IllegalStateException} que dice por qué.
 */
public final class Sesion {
    private static final Map<UUID, Sesion> ABIERTAS = new HashMap<>();
    private static final Pattern NOMBRE = Pattern.compile("[\\p{L}\\d_-]+");
    /** Grabar o terminar en un punto que ya existe exige estar junto a él. */
    private static final double JUNTO = 3;
    /** Al grabar, a esta distancia se da por hecho que pasó por un punto que ya existía. */
    private static final double PASO_POR = 0.8;

    private final Poblacion poblacion;
    private final String nombre;
    private final Dibujo dibujo = new Dibujo(this);
    /** Lo que decía cada archivo antes de cada cambio, para poder deshacerlo. Null si no existía. */
    private final Deque<Map<String, String>> anteriores = new ArrayDeque<>();
    private Trazo trazo;
    private String mundoDelTrazo;

    private Sesion(Poblacion poblacion, String nombre) {
        this.poblacion = poblacion;
        this.nombre = nombre;
    }

    /** Los puntos nuevos irán a caminos/«nombre».yml, que se crea al marcar el primero. */
    public static void abrir(ServerPlayer jugador, Poblacion poblacion, String nombre) {
        if (!NOMBRE.matcher(nombre).matches()) {
            throw new IllegalStateException("El nombre del archivo solo puede llevar letras, números y _");
        }
        ABIERTAS.put(jugador.getUUID(), new Sesion(poblacion, nombre));
    }

    public static boolean cerrar(ServerPlayer jugador) {
        return ABIERTAS.remove(jugador.getUUID()) != null;
    }

    public static void cerrarTodas() {
        ABIERTAS.clear();
    }

    public static Sesion de(ServerPlayer jugador) {
        return ABIERTAS.get(jugador.getUUID());
    }

    public static void tick(ServerPlayer jugador) {
        Sesion sesion = ABIERTAS.get(jugador.getUUID());
        if (sesion != null) {
            if (sesion.trazo != null) {
                sesion.pisar(jugador);
            }
            sesion.dibujo.tick(jugador);
        }
    }

    String archivo() {
        return "caminos/" + nombre + ".yml";
    }

    Trazo trazo() {
        return trazo;
    }

    Datos datos() {
        return poblacion.datos();
    }

    private Caminos caminos() {
        return poblacion.datos().caminos();
    }

    static String mundo(ServerPlayer jugador) {
        return jugador.level().dimension().location().toString();
    }

    // ---- Escribir en los archivos ----

    /** Hace el cambio en esos archivos, si todos quedan bien escritos, y lo pone en uso. */
    private void cambiar(ServerPlayer jugador, List<String> archivos, Consumer<HojaDeCaminos> cambio) throws IOException {
        cambiar(jugador, archivos, (archivo, hoja) -> cambio.accept(hoja));
    }

    /** Lo mismo, si lo que se escribe depende de en qué archivo. */
    void cambiar(ServerPlayer jugador, List<String> archivos, BiConsumer<String, HojaDeCaminos> cambio) throws IOException {
        Map<String, String> antes = new HashMap<>();
        Map<String, String> nuevos = new HashMap<>();
        for (String archivo : archivos) {
            Path ruta = Archivador.carpeta().resolve(archivo);
            String texto = Files.exists(ruta) ? Files.readString(ruta) : null;
            HojaDeCaminos hoja = texto != null ? new HojaDeCaminos(texto) : HojaDeCaminos.nueva(mundo(jugador));
            String antesDelCambio = hoja.texto();
            cambio.accept(archivo, hoja);
            List<Problema> problemas = hoja.problemas(archivo);
            if (!problemas.isEmpty()) {
                throw new IllegalStateException(problemas.getFirst().toString());
            }
            if (!hoja.texto().equals(antesDelCambio)) {
                antes.put(archivo, texto);
                nuevos.put(archivo, hoja.texto());
            }
        }
        escribir(nuevos);
        anteriores.push(antes);
    }

    private void escribir(Map<String, String> textos) throws IOException {
        for (Map.Entry<String, String> archivo : textos.entrySet()) {
            Path ruta = Archivador.carpeta().resolve(archivo.getKey());
            if (archivo.getValue() == null) {
                Files.deleteIfExists(ruta);
            } else {
                Files.createDirectories(ruta.getParent());
                Files.writeString(ruta, archivo.getValue());
            }
        }
        Archivador.cargar(poblacion);
        dibujo.olvidar();
    }

    public void deshacer() throws IOException {
        if (anteriores.isEmpty()) {
            throw new IllegalStateException("No hay nada que deshacer");
        }
        escribir(anteriores.pop());
    }

    /** Los dos últimos cambios se hicieron juntos: se deshacen juntos. */
    void juntarCambios() {
        Map<String, String> ultimo = anteriores.pop();
        ultimo.forEach((archivo, texto) -> {
            if (!anteriores.peek().containsKey(archivo)) {
                anteriores.peek().put(archivo, texto);
            }
        });
    }

    /** Todos los de caminos/, y el de la sesión aunque todavía no exista. */
    List<String> todosLosArchivos() {
        return Stream.concat(datos().archivosDeCaminos().stream(), Stream.of(archivo())).distinct().toList();
    }

    /** Los puntos nuevos van al archivo de la sesión, que debe ser de este mundo. */
    static void exigirMundo(HojaDeCaminos hoja, ServerPlayer jugador) {
        if (!hoja.mundo().equals(mundo(jugador))) {
            throw new IllegalStateException("Ese archivo es del mundo «" + hoja.mundo() + "». Usa otro para este mundo");
        }
    }

    // ---- Puntos ----

    /** Marca un punto donde está parado el jugador, o trae aquí uno que ya existía. */
    public void punto(ServerPlayer jugador, String cual) throws IOException {
        String dueno = datos().archivoDelPunto(cual);
        Trazo.Huella aqui = aqui(jugador, cual);
        cambiar(jugador, List.of(dueno == null ? archivo() : dueno), hoja -> {
            exigirMundo(hoja, jugador);
            poner(hoja, aqui, jugador);
        });
    }

    static void poner(HojaDeCaminos hoja, Trazo.Huella huella, ServerPlayer jugador) {
        hoja.ponerPunto(huella.punto(), huella.x(), huella.y(), huella.z());
        if (huella.puerta()) {
            hoja.ponerDato(huella.punto(), "estrecho", "sí");
        }
        if (Terreno.hayTecho(jugador.level(), huella.x(), huella.y(), huella.z())) {
            hoja.ponerDato(huella.punto(), "techo", "sí");
        }
    }

    /** Quien llegue a ese punto mirará hacia donde mira ahora el jugador. */
    public void mirar(ServerPlayer jugador, String cual) throws IOException {
        exigir(cual);
        int grados = Math.round(Mth.wrapDegrees(jugador.getYRot()) / 15) * 15;
        cambiar(jugador, List.of(datos().archivoDelPunto(cual)),
                hoja -> hoja.ponerDato(cual, "mira", Integer.toString(grados)));
    }

    /** Anota qué necesidades se satisfacen en ese punto, o las quita si no se da ninguna. */
    public void sirvePara(ServerPlayer jugador, String cual, List<String> necesidades) throws IOException {
        exigir(cual);
        List<String> limpias = necesidades.stream()
                .filter(una -> !una.isBlank() && !una.equals("nada") && !una.equals("ninguna"))
                .distinct().toList();
        cambiar(jugador, List.of(datos().archivoDelPunto(cual)), hoja -> {
            if (limpias.isEmpty()) {
                hoja.quitarDato(cual, "sirve_para");
            } else {
                hoja.ponerDato(cual, "sirve_para",
                        limpias.size() == 1 ? limpias.getFirst() : "[" + String.join(", ", limpias) + "]");
            }
        });
    }

    /** Vuelve a mirar qué puntos de este archivo tienen techo, por si se construyó algo después. Devuelve cuántos cambiaron. */
    public int techos(ServerPlayer jugador) throws IOException {
        List<Punto> suyos = caminos().puntos().stream().filter(punto -> archivo().equals(datos().archivoDelPunto(punto.nombre())))
                .filter(punto -> punto.mundo().equals(mundo(jugador)))
                .filter(punto -> jugador.level().isLoaded(BlockPos.containing(punto.x(), punto.y(), punto.z())))
                .filter(punto -> punto.techo() != Terreno.hayTecho(jugador.level(), punto.x(), punto.y(), punto.z())).toList();
        cambiar(jugador, List.of(archivo()), hoja ->
                suyos.forEach(punto -> hoja.ponerDato(punto.nombre(), "techo", punto.techo() ? "no" : "sí")));
        return suyos.size();
    }

    public void borrar(ServerPlayer jugador, String cual) throws IOException {
        exigir(cual);
        List<String> usuarios = quienUsa(cual);
        if (!usuarios.isEmpty()) {
            throw new IllegalStateException("«" + cual + "» está en la agenda de " + usuarios.getFirst()
                    + (usuarios.size() > 1 ? " y " + (usuarios.size() - 1) + " más" : "") + ". Cámbiales el lugar primero");
        }
        cambiar(jugador, datos().archivosDeCaminos(), hoja -> hoja.borrar(cual));
    }

    /** Quiénes tienen ese punto en su agenda. */
    List<String> quienUsa(String cual) {
        return datos().fichas().values().stream()
                .filter(ficha -> ficha.todosLosPasos().anyMatch(paso -> paso.puntos().contains(cual)))
                .map(Ficha::nombre).toList();
    }

    /** Une esos puntos en ese orden. */
    public void unir(ServerPlayer jugador, List<String> puntos) throws IOException {
        if (puntos.size() < 2) {
            throw new IllegalStateException("Escribe dos o más puntos separados por espacios");
        }
        puntos.forEach(this::exigir);
        cambiar(jugador, List.of(archivo()), hoja -> hoja.unir(puntos, 0));
    }

    /** Entre cuáles de esos puntos, unidos en ese orden, no se puede ir y volver caminando. */
    private List<String> estorbados(ServerPlayer jugador, List<String> puntos) {
        List<String> estorbados = new ArrayList<>();
        for (int i = 1; i < puntos.size(); i++) {
            Punto a = caminos().punto(puntos.get(i - 1));
            Punto b = caminos().punto(puntos.get(i));
            if (!seCamina(jugador, a, b)) {
                estorbados.add("«" + a.nombre() + "» y «" + b.nombre() + "»");
            }
        }
        return estorbados;
    }

    private Punto exigir(String cual) {
        Punto punto = caminos().punto(cual);
        if (punto == null) {
            throw new IllegalStateException("No existe el punto «" + cual + "»");
        }
        return punto;
    }

    static boolean seCamina(ServerPlayer jugador, Punto a, Punto b) {
        return Terreno.seCamina(jugador.level(), a.x(), a.y(), a.z(), b.x(), b.y(), b.z());
    }

    // ---- Grabar caminando ----

    public boolean grabando() {
        return trazo != null;
    }

    /** Lo caminado no se guarda. */
    public void cancelar() {
        trazo = null;
    }

    /** Termina y cuenta cómo quedó. */
    public String terminarYContar(ServerPlayer jugador, String hasta) throws IOException {
        Grabacion.Resultado camino = terminar(jugador, hasta);
        String ancho = camino.ancho() == 0 ? "" : " de " + Math.round(camino.ancho()) + " bloques de ancho";
        String dicho = camino.carrilDe() != null
                ? "Es otro carril de la calle de «" + camino.carrilDe() + "». Queda como una sola calle" + ancho
                : "Camino guardado" + (hasta.isEmpty() ? "" : " hasta «" + hasta + "»") + ancho + " con " + camino.puntos().size() + " puntos";
        return dicho + (camino.cruces() == 0 ? "" : camino.cruces() == 1 ? ". Se unió con la calle que cruza"
                : ". Se unió con las " + camino.cruces() + " calles que cruza") + avisoDeEstorbos(jugador, camino.puntos());
    }

    /** Vacío si se puede ir y volver por todos. */
    public String avisoDeEstorbos(ServerPlayer jugador, List<String> puntos) {
        List<String> estorbados = estorbados(jugador, puntos);
        return estorbados.isEmpty() ? "" : ", pero no se puede ir y volver entre " + String.join(", ", estorbados)
                + ". Quita lo que estorba o marca un punto en medio";
    }

    /** Desde aquí, todo lo que camine el jugador queda grabado. Sin nombre, el mod pone uno. */
    public void grabar(ServerPlayer jugador, String inicio) {
        Trazo nuevo = new Trazo();
        nuevo.pisar(extremo(jugador, inicio));
        trazo = nuevo;
        mundoDelTrazo = mundo(jugador);
    }

    /** El principio o el final de lo que se graba: un punto que ya existía o uno nuevo donde está el jugador. */
    private Trazo.Huella extremo(ServerPlayer jugador, String cual) {
        Punto punto = cual.isBlank() ? caminos().cercano(mundo(jugador), jugador.getX(), jugador.getY(), jugador.getZ(), 1.5)
                : caminos().punto(cual);
        if (punto == null && cual.isBlank()) {
            return aqui(jugador, null);
        }
        if (punto == null) {
            if (!NOMBRE.matcher(cual).matches()) {
                throw new IllegalStateException("El nombre de un punto solo puede llevar letras, números y _");
            }
            return aqui(jugador, cual);
        }
        if (!punto.mundo().equals(mundo(jugador)) || jugador.distanceToSqr(punto.x(), punto.y(), punto.z()) > JUNTO * JUNTO) {
            throw new IllegalStateException("«" + cual + "» ya existe y está lejos de aquí. Párate junto a él o usa otro nombre");
        }
        return huella(punto);
    }

    private static Trazo.Huella huella(Punto punto) {
        return new Trazo.Huella(punto.nombre(), punto.x(), punto.y(), punto.z(), punto.estrecho());
    }

    /** El suelo donde está parado. En una puerta, justo en el centro. */
    private static Trazo.Huella aqui(ServerPlayer jugador, String cual) {
        double suelo = Terreno.sueloDebajo(jugador.level(), jugador.getX(), jugador.getY(), jugador.getZ());
        if (Double.isNaN(suelo)) {
            throw new IllegalStateException("Estás muy alto. Baja al suelo");
        }
        BlockState bloque = jugador.level().getBlockState(BlockPos.containing(jugador.getX(), suelo + 0.1, jugador.getZ()));
        boolean puerta = bloque.getBlock() instanceof DoorBlock || bloque.getBlock() instanceof FenceGateBlock;
        return new Trazo.Huella(cual, puerta ? Mth.floor(jugador.getX()) + 0.5 : jugador.getX(), suelo,
                puerta ? Mth.floor(jugador.getZ()) + 0.5 : jugador.getZ(), puerta);
    }

    private void pisar(ServerPlayer jugador) {
        if (!mundo(jugador).equals(mundoDelTrazo)) {
            trazo = null;
            return;
        }
        Punto cerca = caminos().cercano(mundoDelTrazo, jugador.getX(), jugador.getY(), jugador.getZ(), PASO_POR);
        if (cerca != null) {
            trazo.pisar(huella(cerca));
        } else if (!Double.isNaN(Terreno.sueloDebajo(jugador.level(), jugador.getX(), jugador.getY(), jugador.getZ()))) {
            trazo.pisar(aqui(jugador, null));
        }
    }

    /** Guarda lo caminado como una calle con su ancho, o como otro carril si ya había una ahí. */
    public Grabacion.Resultado terminar(ServerPlayer jugador, String hasta) throws IOException {
        if (trazo == null) {
            throw new IllegalStateException("No estás grabando. Empieza con /rebalia camino grabar <nombre>");
        }
        trazo.pisar(extremo(jugador, hasta));
        var resultado = new Grabacion(this, jugador).guardar(trazo);
        trazo = null;
        return resultado;
    }
}
