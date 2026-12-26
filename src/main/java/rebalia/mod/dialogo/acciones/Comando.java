package rebalia.mod.dialogo.acciones;

import rebalia.mod.dialogo.Accion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.dialogo.Menciones;
import rebalia.mod.dialogo.Textos;

/** «comando: effect give {jugador} minecraft:speed 30». Lo ejecuta el servidor, con los límites de los ajustes. */
public record Comando(String comando) implements Accion {
    public static Accion leer(Lectura lectura) {
        return new Comando(lectura.nombre("comando", Menciones.Tipo.COMANDO).replaceFirst("^/", ""));
    }

    @Override
    public void hacer(Contexto contexto) {
        contexto.comando(Textos.clave(comando, contexto));
    }
}
