package rebalia.mod.cliente.editor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.components.AbstractWidget;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Campo;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.datos.Hoja;
import rebalia.mod.datos.Nodo;
import rebalia.mod.dinero.LectorDeTienda;
import rebalia.mod.mente.Fe;

/** Los renglones para cambiar un «si» o un «hacer»: cada condición o acción con sus campos. */
final class ListaDeFormas {
    private static final String NO = "no";
    private final Pestana pestana;
    /** Las que tienen a la vista sus campos opcionales. */
    private final Set<String> abiertas = new HashSet<>();

    ListaDeFormas(Pestana pestana) {
        this.pestana = pestana;
    }

    void condiciones(Panel panel, Object... ruta) {
        lista(panel, "Solo si…", "＋ Condición", "Qué debe cumplirse", Forma.CONDICIONES, ruta);
    }

    void acciones(Panel panel, Object... ruta) {
        lista(panel, "Lo que pasa", "＋ Acción", "Qué debe pasar", Forma.ACCIONES, ruta);
    }

    private void lista(Panel panel, String titulo, String agregar, String pregunta, List<Forma> formas, Object... ruta) {
        List<Escoger.Opcion> opciones = formas.stream().map(una -> new Escoger.Opcion(una.inicial(), una.nombre(), una.clave())).toList();
        panel.agregar(new Letrero(titulo, 0, Estilo.TENUE), Boton.justo(agregar, () -> new Escoger(pregunta, opciones, "", false,
                inicial -> pestana.cambiar(hoja -> hoja.agregar(inicial, ruta))).abrir()));
        for (Object[] una : rutas(ruta)) {
            una(panel, formas, una);
        }
    }

    /** Se puede escribir una lista o una sola, sin lista. */
    private List<Object[]> rutas(Object... ruta) {
        Nodo nodo = pestana.hoja().nodo(ruta);
        if (nodo == null) {
            return List.of();
        }
        if (!nodo.esLista()) {
            return List.<Object[]>of(ruta);
        }
        List<Object[]> todas = new ArrayList<>();
        for (int i = 0; i < nodo.lista().size(); i++) {
            todas.add(Pestana.mas(ruta, i));
        }
        return todas;
    }

    private void una(Panel panel, List<Forma> formas, Object... ruta) {
        Hoja hoja = pestana.hoja();
        List<String> suyos = hoja.claves(ruta);
        boolean alReves = suyos.equals(List.of(NO)) && hoja.nodo(Pestana.mas(ruta, NO)).esMapa();
        Object[] dentro = alReves ? Pestana.mas(ruta, NO) : ruta;
        List<String> campos = hoja.claves(dentro);
        Forma forma = formas.stream().filter(una -> campos.contains(una.clave())).findFirst().orElse(null);
        Boton quitar = Boton.justo("×", () -> pestana.cambiar(cual -> cual.quitar(ruta))).ayuda("Quitar");
        // Lo que no tiene su propio renglón se escribe como en el archivo.
        boolean conocida = forma != null && forma.datos().stream().map(Forma.Dato::clave).toList().containsAll(campos)
                && campos.stream().allMatch(campo -> hoja.nodo(Pestana.mas(dentro, campo)) == null
                        || hoja.nodo(Pestana.mas(dentro, campo)).esTexto());
        if (!conocida) {
            panel.agregar(new Campo(hoja.enUnaLinea(ruta), "", texto -> pestana.editor.cambiar(String.join("/", campos), cual ->
                    cual.poner(texto, ruta))).ayuda("Escrito como en el archivo. En LEEME.md están todas"), quitar);
            return;
        }
        List<AbstractWidget> piezas = new ArrayList<>();
        int nombre = Math.min(panel.anchoDelNombre(), 80);
        if (formas == Forma.CONDICIONES) {
            piezas.add(Boton.justo(alReves ? "No" : "Sí", () -> pestana.cambiar(cual -> {
                String texto = cual.enUnaLinea(dentro);
                cual.poner(alReves ? texto : "{no: " + texto + "}", ruta);
            })).ayuda(alReves ? "Se cumple cuando esto NO pasa. Toca para cambiarlo" : "Se cumple cuando esto pasa. Toca para que sea al revés"));
        }
        piezas.add(new Letrero(forma.nombre(), nombre, Estilo.TEXTO));
        piezas.add(dato(forma.datos().getFirst(), dentro));
        List<Forma.Dato> opcionales = forma.datos().subList(1, forma.datos().size());
        String cual = List.of(ruta).toString();
        boolean abierta = abiertas.contains(cual) || opcionales.stream().anyMatch(dato -> campos.contains(dato.clave()));
        if (!opcionales.isEmpty()) {
            piezas.add(Boton.justo("…", () -> {
                if (!abiertas.remove(cual)) {
                    abiertas.add(cual);
                }
                pestana.editor.rearmar();
            }).encendido(abierta).ayuda("Más opciones"));
        }
        piezas.add(quitar);
        panel.agregar(piezas.toArray(AbstractWidget[]::new));
        if (abierta) {
            for (int i = 0; i < opcionales.size(); i += 2) {
                List<AbstractWidget> dos = new ArrayList<>();
                for (Forma.Dato dato : opcionales.subList(i, Math.min(i + 2, opcionales.size()))) {
                    dos.add(new Letrero("  " + dato.nombre(), 48, Estilo.TENUE));
                    dos.add(dato(dato, dentro));
                }
                panel.agregar(dos.toArray(AbstractWidget[]::new));
            }
        }
    }

    private AbstractWidget dato(Forma.Dato dato, Object... dentro) {
        Object[] ruta = Pestana.mas(dentro, dato.clave());
        String actual = pestana.hoja().texto(ruta);
        return switch (dato.tipo()) {
            case TEXTO -> new Campo(actual, dato.pista(), texto -> pestana.escribir(texto, ruta));
            case OBJETO -> Selector.de("Qué objeto", actual, "Escoger", Listas::objetos, true, elegido -> pestana.poner(elegido, ruta));
            case SONIDO -> Selector.de("Qué sonido", actual, "Escoger", Listas::sonidos, true, elegido -> pestana.poner(elegido, ruta));
            case PUNTO -> Selector.de("Qué lugar", actual, "Escoger", Listas::puntos, true, elegido -> pestana.poner(elegido, ruta));
            case DIA -> Selector.de("Qué día", actual, "Escoger", () -> Listas.compartidos(Mostrador.indice().dias()), true,
                    elegido -> pestana.poner(elegido, ruta));
            case NPC -> Selector.de("Quién", actual, "Escoger", Listas::npcs, false, elegido -> pestana.poner(elegido, ruta));
            case FE -> Selector.de("Qué fe", actual, "Escoger", () -> Listas.con(
                    List.of(new Escoger.Opcion(Fe.NINGUNA, "Ninguna", "")),
                    Listas.conNombre(Mostrador.indice().fes())), true, elegido -> pestana.poner(elegido, ruta));
            case CARTA -> Selector.de("Qué carta", actual, "Escoger", () -> Listas.compartidos(Mostrador.indice().cartas()), true,
                    elegida -> pestana.poner(elegida, ruta));
            case TIENDA -> Selector.entre("Qué abre", actual, Listas.con(List.of(
                    new Escoger.Opcion(LectorDeTienda.LA_SUYA, "Su tienda", "la que dice en la pestaña «Tienda»"),
                    new Escoger.Opcion(LectorDeTienda.CAJERO, "El cajero", "")), Listas.compartidos(Mostrador.indice().tiendas())),
                    elegida -> pestana.poner(elegida, ruta));
            case ENTRE -> {
                List<Escoger.Opcion> opciones = Listas.simples(dato.valores());
                if (!dato.pista().isEmpty()) {
                    opciones = Listas.con(List.of(new Escoger.Opcion("", dato.pista(), "")), opciones);
                }
                yield Selector.entre(dato.nombre(), actual, opciones, elegido -> pestana.poner(elegido, ruta));
            }
        };
    }
}
