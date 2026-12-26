package rebalia.mod.cliente.editor;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.item.ItemInput;
import net.minecraft.world.item.ItemStack;
import rebalia.mod.charla.Objetos;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Campo;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.datos.Hoja;
import rebalia.mod.dinero.LectorDeTienda;
import rebalia.mod.mercado.Dinero;

/** En un NPC, qué tienda atiende. En una tienda, lo que vende y lo que compra, con sus precios. */
final class Tiendas extends Pestana {
    private static final String TIENDA = "tienda";
    private final ListaDeFormas formas = new ListaDeFormas(this);
    /** Las cosas que tienen a la vista sus detalles. */
    private final Set<String> abiertas = new HashSet<>();

    Tiendas(Editor editor) {
        super(editor);
    }

    @Override
    String nombre() {
        return "Tienda";
    }

    @Override
    void llenar(Panel panel) {
        if (editor.esNpc()) {
            cual(panel);
            return;
        }
        panel.campo("Nombre", campo("El que lleve quien atiende", "nombre").ayuda("Lo que se lee arriba de la ventana"));
        panel.campo("Paga al día", campo("Lo de los ajustes", "tope")
                .ayuda("Lo más que le paga a cada jugador por día de verdad, en monedas de tier 1. Con 0 no hay límite"));
        lista(panel, true);
        lista(panel, false);
        panel.titulo("Cuándo abre");
        formas.condiciones(panel, "si");
        if (hoja().nodo("si") != null) {
            panel.campo("Si no abre", campo("Ahora está cerrado", "cerrada").ayuda("Lo que contesta quien atiende"));
        }
    }

    // ---- En un NPC ----

    private void cual(Panel panel) {
        String actual = hoja().texto(TIENDA);
        List<Escoger.Opcion> opciones = Listas.con(List.of(new Escoger.Opcion("", "No tiene", ""),
                new Escoger.Opcion(LectorDeTienda.CAJERO, "Cajero", "guarda y cambia dinero")), Listas.compartidos(Mostrador.indice().tiendas()));
        var selector = Selector.entre("Qué tienda atiende", actual, opciones, elegida -> poner(elegida, TIENDA));
        var archivo = Mostrador.indice().tiendas().stream().filter(una -> una.id().equals(actual)).findFirst().orElse(null);
        if (archivo == null) {
            panel.campo("Tienda", selector);
        } else {
            panel.campo("Tienda", selector, Boton.justo("Abrir", () -> Mostrador.pedir(archivo.archivo())).ayuda("Cambiar lo que vende y compra"));
        }
        panel.nota("Varios NPCs pueden atender la misma, y entonces comparten lo que hay. Para crear una, vuelve a la lista y entra a «Tiendas».");
        if (!actual.isEmpty() && hoja().nodo(Dialogos.DIALOGO) != null) {
            panel.nota("Como tiene diálogo, al hacerle clic habla primero. Para llegar a su tienda hace falta una respuesta "
                    + "con la acción «Abrir», en la pestaña «Diálogo».");
        }
    }

    // ---- En una tienda ----

    private void lista(Panel panel, boolean seVende) {
        String campo = seVende ? "vende" : "compra";
        panel.titulo(seVende ? "Vende" : "Compra");
        panel.nota(seVende ? "Los precios van en monedas de tier 1." : "Lo que le paga al jugador. Para algo que valga menos de una moneda, junta varios.");
        for (int i = 0; i < hoja().cuantos(campo); i++) {
            cosa(panel, seVende, campo, i);
        }
        String precio = seVende ? ", precio: 10}" : ", paga: 1}";
        panel.agregar(new Boton("＋ Escoger una cosa", () -> new Escoger(seVende ? "Qué vende" : "Qué compra", Listas.objetos(), "", true,
                        elegido -> agregar(elegido, precio, campo)).abrir()),
                new Boton("＋ Lo que llevo en la mano", () -> agregar(enLaMano(), precio, campo))
                        .ayuda("Con su nombre, sus encantos y su color").activo(!enLaMano().isEmpty()));
    }

    private void agregar(String objeto, String precio, String campo) {
        editor.cambiar("", hoja -> hoja.agregar("{objeto: " + Hoja.citar(objeto) + precio, campo));
        // La lista de lo que vende queda en medio de la pestaña, así que solo se baja hasta la segunda.
        if (campo.equals("compra")) {
            editor.rearmarAlFinal();
        } else {
            editor.rearmar();
        }
    }

    /** Escrito como en /give, o "" si no lleva nada o es una moneda. */
    private static String enLaMano() {
        var jugador = Minecraft.getInstance().player;
        ItemStack lleva = jugador.getMainHandItem();
        return lleva.isEmpty() || Dinero.tier(lleva) >= 0 ? ""
                : new ItemInput(lleva.getItemHolder(), lleva.getComponentsPatch()).serialize(jugador.registryAccess());
    }

    private void cosa(Panel panel, boolean seVende, String campo, int cual) {
        Object[] una = {campo, cual};
        String clave = campo + cual;
        boolean conDetalles = abiertas.contains(clave);
        int cuantas = hoja().cuantos(campo);
        panel.abrirCaja();
        String objeto = hoja().texto(mas(una, "objeto"));
        panel.agregar(numero("1", mas(una, "cantidad")).ancho(28).ayuda("Cuántos van por ese precio"), new Letrero("×", 6, Estilo.TENUE),
                objeto(seVende, objeto, mas(una, "objeto")),
                new Letrero("por", 19, Estilo.TENUE),
                numero("10", mas(una, seVende ? "precio" : "paga")).ancho(44).ayuda("En monedas de tier 1"),
                Boton.justo("…", () -> {
                    if (!abiertas.remove(clave)) {
                        abiertas.add(clave);
                    }
                    editor.rearmar();
                }).encendido(conDetalles).ayuda("Cuántos hay, a quién y su orden"),
                Boton.justo("×", () -> {
                    abiertas.clear();
                    cambiar(hoja -> hoja.quitar(una));
                }).ayuda("Quitar"));
        if (conDetalles) {
            detalles(panel, seVende, una);
            panel.agregar(new Boton("↑ Subir", () -> mover(campo, cual, cual - 1)).activo(cual > 0),
                    new Boton("↓ Bajar", () -> mover(campo, cual, cual + 1)).activo(cual < cuantas - 1));
        }
        panel.cerrarCaja();
    }

    /** Se lee su nombre en vez de cómo está escrito, que con componentes es muy largo. */
    private Selector objeto(boolean seVende, String actual, Object... ruta) {
        var selector = Selector.de(seVende ? "Qué vende" : "Qué compra", actual, "Escoger", Listas::objetos, true, elegido -> poner(elegido, ruta));
        ItemStack leido = Objetos.leer(actual, Minecraft.getInstance().player.registryAccess());
        if (leido != null) {
            selector.setMessage(leido.getHoverName());
            selector.ayuda(actual);
        }
        return selector;
    }

    private void detalles(Panel panel, boolean seVende, Object... una) {
        String limite = seVende ? "hay" : "hasta";
        panel.campo(seVende ? "Cuántas hay" : "Compra hasta", numero("Sin límite", mas(una, limite))
                .ayuda("Cuántas veces, entre todos los jugadores, antes de que se acabe"));
        if (!hoja().texto(mas(una, limite)).isEmpty()) {
            panel.campo("Se surte", numero("Todo", mas(una, "surte")).ayuda("Cuántas de esas veces recupera por día del juego. Con 0, nunca"));
        }
        if (!seVende) {
            boolean cualquiera = diceQueSi(mas(una, "cualquiera"));
            panel.campo("Acepta", new Boton("Solo nuevo", () -> poner("", mas(una, "cualquiera"))).encendido(!cualquiera),
                    new Boton("También usado", () -> poner("sí", mas(una, "cualquiera"))).encendido(cualquiera)
                            .ayuda("Gastado, encantado o con nombre. Nunca una caja con cosas dentro"));
        }
        formas.condiciones(panel, mas(una, "si"));
        if (hoja().nodo(mas(una, "si")) != null) {
            panel.campo("Si no", campo("No se ve", mas(una, "motivo")).ayuda("Por qué no se lo vende. Vacío, ni siquiera sale en la lista"));
        }
    }

    private void mover(String campo, int desde, int hasta) {
        abiertas.remove(campo + desde);
        abiertas.add(campo + hasta);
        cambiar(hoja -> hoja.mover(desde, hasta, campo));
    }

    private Campo campo(String pista, Object... ruta) {
        return new Campo(hoja().texto(ruta), pista, texto -> escribir(texto, ruta));
    }

    /** Si se borra, se quita el campo; si solo se está corrigiendo, el servidor dirá qué le falta. */
    private Campo numero(String pista, Object... ruta) {
        var campo = campo(pista, ruta);
        campo.setFilter(escrito -> escrito.chars().allMatch(letra -> letra >= '0' && letra <= '9'));
        return campo;
    }
}
