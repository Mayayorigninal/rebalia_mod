// Origen: Blockphone, common/src/main/java/dev/blockphone/api/client/PhoneApp.java
package rebalia.mod.cliente.celular;

import java.util.function.Supplier;

/**
 * Una aplicación del celular. Tiene su pantalla, o hace algo y ya, pero no las dos cosas.
 *
 * @param pantalla    se hace una nueva cada vez que se abre, o null
 * @param accion      lo que hace si no tiene pantalla, o null
 * @param soloEdicion si solo aparece en el modo edición del celular
 */
public record App(String id, String nombre, Simbolo simbolo, Supplier<PantallaDeApp> pantalla, Runnable accion, boolean soloEdicion) {
    static App conPantalla(String id, String nombre, Simbolo simbolo, Supplier<PantallaDeApp> pantalla) {
        return new App(id, nombre, simbolo, pantalla, null, false);
    }

    static App deEdicion(String id, String nombre, Simbolo simbolo, Supplier<PantallaDeApp> pantalla) {
        return new App(id, nombre, simbolo, pantalla, null, true);
    }

    static App queHace(String id, String nombre, Simbolo simbolo, Runnable accion) {
        return new App(id, nombre, simbolo, null, accion, false);
    }

    static App queHaceEdicion(String id, String nombre, Simbolo simbolo, Runnable accion) {
        return new App(id, nombre, simbolo, null, accion, true);
    }
}
