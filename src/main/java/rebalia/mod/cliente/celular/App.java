// Origen: Blockphone, common/src/main/java/dev/blockphone/api/client/PhoneApp.java
package rebalia.mod.cliente.celular;

import java.util.function.Supplier;

/**
 * Una aplicación del celular. Tiene su pantalla, o hace algo y ya, pero no las dos cosas.
 *
 * @param pantalla se hace una nueva cada vez que se abre, o null
 * @param accion   lo que hace si no tiene pantalla, o null
 */
public record App(String id, String nombre, Simbolo simbolo, Supplier<PantallaDeApp> pantalla, Runnable accion) {
    static App conPantalla(String id, String nombre, Simbolo simbolo, Supplier<PantallaDeApp> pantalla) {
        return new App(id, nombre, simbolo, pantalla, null);
    }

    static App queHace(String id, String nombre, Simbolo simbolo, Runnable accion) {
        return new App(id, nombre, simbolo, null, accion);
    }
}
