package rebalia.mod.dinero;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import rebalia.mod.datos.Campos;
import rebalia.mod.datos.Nodo;
import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.dialogo.Menciones;

/** Lee un archivo de tiendas/. */
public final class LectorDeTienda {
    /** En el campo «tienda» de un NPC o en «abrir»: la ventana del banco. */
    public static final String CAJERO = "cajero";
    /** En «abrir»: la del NPC que habla. */
    public static final String LA_SUYA = "tienda";
    private static final int MAXIMO_DE_RENGLONES = 200;
    private static final int MAXIMO_DE_EXISTENCIAS = 1_000_000;

    private final Campos campos;
    private final Menciones menciones = new Menciones();

    private LectorDeTienda(Campos campos) {
        this.campos = campos;
    }

    public static Tienda leer(String id, Campos campos) {
        return new LectorDeTienda(campos).leer(id);
    }

    private Tienda leer(String id) {
        if (Set.of(CAJERO, LA_SUYA).contains(id)) {
            campos.error(campos.linea(), "una tienda no se puede llamar «" + id + "», porque esa palabra ya significa otra "
                    + "cosa. Cámbiale el nombre al archivo");
        }
        String nombre = campos.texto("nombre", null);
        Condicion si = new Lectura(campos, menciones).condicion("si");
        String cerrada = campos.texto("cerrada", "Ahora está cerrado");
        if (si == Condicion.SIEMPRE && campos.tiene("cerrada")) {
            campos.aviso(campos.linea("cerrada"), "esto nunca se verá, porque la tienda no tiene «si» y siempre abre");
        }
        Long tope = campos.tiene("tope") ? (long) campos.numero("tope", 0, 0, Monedas.PRECIO_MAXIMO) : null;
        List<Renglon> vende = renglones("vende", true);
        List<Renglon> compra = renglones("compra", false);
        if (vende.isEmpty() && compra.isEmpty()) {
            campos.aviso(campos.linea(), "esta tienda no tiene nada en «vende» ni en «compra»");
        }
        campos.cerrar();
        return new Tienda(id, campos.archivo(), nombre, si, cerrada, vende, compra, tope, menciones);
    }

    private List<Renglon> renglones(String campo, boolean seVende) {
        Nodo nodo = campos.nodo(campo);
        if (nodo == null) {
            return List.of();
        }
        String ejemplo = seVende ? "«- {objeto: minecraft:bread, precio: 3}»" : "«- {objeto: minecraft:wheat, cantidad: 16, paga: 1}»";
        if (!nodo.esLista()) {
            campos.error(nodo.linea(), "«" + campo + "» es una lista, con una cosa por línea, como " + ejemplo);
            return List.of();
        }
        if (nodo.lista().size() > MAXIMO_DE_RENGLONES) {
            campos.error(nodo.linea(), "en «" + campo + "» caben " + MAXIMO_DE_RENGLONES + " cosas y hay " + nodo.lista().size());
        }
        List<Renglon> renglones = new ArrayList<>();
        for (Nodo uno : nodo.lista()) {
            if (!uno.esMapa()) {
                campos.error(uno.linea(), "aquí va una cosa con su precio, como " + ejemplo);
                continue;
            }
            Renglon renglon = renglon(campos.de(uno), seVende);
            if (renglones.stream().anyMatch(otro -> otro.clave().equals(renglon.clave()))) {
                campos.error(uno.linea(), "«" + renglon.objeto() + "» está dos veces con la misma cantidad. Deja una");
            }
            renglones.add(renglon);
        }
        return List.copyOf(renglones);
    }

    private Renglon renglon(Campos uno, boolean seVende) {
        var lectura = new Lectura(uno, menciones);
        String objeto = lectura.nombre("objeto", Menciones.Tipo.OBJETO);
        if (objeto.startsWith("#")) {
            uno.error(uno.linea("objeto"), "aquí va un solo objeto, no una etiqueta. Pon cada uno en su línea");
        }
        if (Reservados.esMoneda(objeto)) {
            uno.error(uno.linea("objeto"), "una tienda no puede vender ni comprar monedas. Para cambiar unas por otras está el cajero");
        }
        int cantidad = (int) uno.numero("cantidad", 1, 1, 6400);
        String campoDelPrecio = seVende ? "precio" : "paga";
        uno.textoObligatorio(campoDelPrecio);
        long precio = entero(uno, campoDelPrecio);
        String limite = seVende ? "hay" : "hasta";
        int hay = uno.tiene(limite) ? (int) uno.numero(limite, 1, 1, MAXIMO_DE_EXISTENCIAS) : Renglon.SIN_LIMITE;
        int surte = uno.tiene("surte") ? (int) uno.numero("surte", 0, 0, MAXIMO_DE_EXISTENCIAS) : Math.max(hay, 0);
        if (hay == Renglon.SIN_LIMITE && uno.tiene("surte")) {
            uno.error(uno.linea("surte"), "«surte» va junto a «" + limite + "». Sin «" + limite + "», nunca se acaba");
        }
        boolean cualquiera = !seVende && uno.siNo("cualquiera", false);
        Condicion si = lectura.condicion("si");
        String motivo = uno.texto("motivo", null);
        if (motivo != null && si == Condicion.SIEMPRE) {
            uno.aviso(uno.linea("motivo"), "este «motivo» nunca se verá, porque no hay «si»");
        }
        uno.cerrar();
        return new Renglon(seVende, objeto, cantidad, precio, hay, surte, cualquiera, si, motivo, uno.linea());
    }

    private static long entero(Campos uno, String campo) {
        double valor = uno.numero(campo, 1, 1, Monedas.PRECIO_MAXIMO);
        if (valor != Math.rint(valor)) {
            uno.error(uno.linea(campo), "«" + campo + "» debe ser un número entero. Para que algo valga menos de una moneda, "
                    + "junta varios con «cantidad», como {cantidad: 16, " + campo + ": 1}");
        }
        return (long) valor;
    }
}
