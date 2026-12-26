package rebalia.mod.cliente.editor;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.Util;
import rebalia.mod.datos.Copias;
import rebalia.mod.datos.Hoja;
import rebalia.mod.datos.Problema;

/** Un archivo abierto en el editor, con lo que se le ha cambiado y cómo deshacerlo. */
final class Documento {
    private static final int PASOS = 200;
    /** Lo que se escribe seguido en un mismo campo se deshace junto. */
    private static final long SEGUIDO = 1500;

    private final String archivo;
    private String huella;
    private String guardado;
    private String texto;
    /** Null si el texto está mal escrito. */
    private Hoja hoja;
    private String error = "";
    private List<Problema> problemas = List.of();
    private List<Copias.Copia> copias = List.of();
    private final Deque<String> atras = new ArrayDeque<>();
    private final Deque<String> adelante = new ArrayDeque<>();
    private String ultimoCampo = "";
    private long ultimoCambio;
    private int version;

    /** @param huella la de lo que hay en el servidor, o "" si aún no existe */
    Documento(String archivo, String huella, String texto) {
        this.archivo = archivo;
        this.huella = huella;
        this.guardado = huella.isEmpty() ? "" : texto;
        usar(texto);
    }

    private void usar(String nuevo) {
        texto = nuevo;
        version++;
        try {
            hoja = new Hoja(nuevo);
            error = "";
        } catch (IllegalStateException malEscrito) {
            hoja = null;
            error = malEscrito.getMessage();
        }
    }

    String archivo() {
        return archivo;
    }

    /** npcs, agendas, dialogos, repertorios o caminos. */
    String carpeta() {
        return archivo.substring(0, archivo.indexOf('/'));
    }

    /** El nombre del archivo, sin carpeta ni «.yml». */
    String id() {
        String corto = archivo.substring(archivo.lastIndexOf('/') + 1);
        return corto.substring(0, corto.lastIndexOf('.'));
    }

    String texto() {
        return texto;
    }

    String huella() {
        return huella;
    }

    Hoja hoja() {
        return hoja;
    }

    String error() {
        return error;
    }

    /** Cambia con cada cambio, para saber si hay que volver a dibujar algo. */
    int version() {
        return version;
    }

    boolean sinGuardar() {
        return !texto.equals(guardado);
    }

    boolean existe() {
        return !huella.isEmpty();
    }

    // ---- Cambiar ----

    /**
     * @param campo qué se está cambiando, o "" si no se debe juntar con el cambio anterior
     * @return lo que salió mal, o null
     */
    String cambiar(String campo, Consumer<Hoja> cambio) {
        try {
            cambio.accept(hoja);
            String nuevo = hoja.texto();
            if (!nuevo.equals(texto)) {
                anotar(campo);
                texto = nuevo;
                version++;
            }
            return null;
        } catch (IllegalStateException | IllegalArgumentException noSePuede) {
            usar(texto);
            return noSePuede.getMessage();
        }
    }

    void escribir(String campo, String nuevo) {
        if (!nuevo.equals(texto)) {
            anotar(campo);
            usar(nuevo);
        }
    }

    private void anotar(String campo) {
        long ahora = Util.getMillis();
        boolean sigue = !campo.isEmpty() && campo.equals(ultimoCampo) && ahora - ultimoCambio < SEGUIDO;
        if (!sigue) {
            atras.push(texto);
            if (atras.size() > PASOS) {
                atras.removeLast();
            }
        }
        adelante.clear();
        ultimoCampo = campo;
        ultimoCambio = ahora;
    }

    boolean puedeDeshacer() {
        return !atras.isEmpty();
    }

    boolean puedeRehacer() {
        return !adelante.isEmpty();
    }

    void deshacer() {
        pasar(atras, adelante);
    }

    void rehacer() {
        pasar(adelante, atras);
    }

    private void pasar(Deque<String> de, Deque<String> a) {
        if (!de.isEmpty()) {
            a.push(texto);
            usar(de.pop());
            ultimoCampo = "";
        }
    }

    // ---- Lo que dice el servidor ----

    /** Ya quedó guardado eso, que puede no ser lo último que se escribió. */
    void alGuardar(String mandado, String nuevaHuella, List<Problema> avisos) {
        guardado = mandado;
        huella = nuevaHuella;
        problemas = List.copyOf(avisos);
    }

    void alRechazar(List<Problema> porque) {
        problemas = List.copyOf(porque);
    }

    /** Lo que se guarde ahora irá encima de lo que acaba de guardar alguien más. */
    void ponerEncimaDe(String nuevaHuella) {
        huella = nuevaHuella;
    }

    /** Olvida lo de aquí y empieza de lo que hay en el servidor. */
    void recargar(String nuevaHuella, String nuevo) {
        escribir("", nuevo);
        guardado = nuevo;
        huella = nuevaHuella;
        problemas = List.of();
    }

    List<Problema> problemas() {
        return problemas;
    }

    List<Copias.Copia> copias() {
        return copias;
    }

    void copias(List<Copias.Copia> nuevas) {
        copias = List.copyOf(nuevas);
    }

    boolean tieneErrores() {
        return problemas.stream().anyMatch(Problema::grave);
    }
}
