package rebalia.mod.dialogo.acciones;

import rebalia.mod.dialogo.Accion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.dialogo.Menciones;

/** «sonido: minecraft:block.bell.use», con «volumen» y «tono». Sale del NPC y lo oyen los que estén cerca. */
public record Sonido(String nombre, double volumen, double tono) implements Accion {
    public static Accion leer(Lectura lectura) {
        return new Sonido(lectura.nombre("sonido", Menciones.Tipo.SONIDO),
                lectura.campos().numero("volumen", 1, 0, 4), lectura.campos().numero("tono", 1, 0.5, 2));
    }

    @Override
    public void hacer(Contexto contexto) {
        contexto.sonar(nombre, volumen, tono);
    }
}
