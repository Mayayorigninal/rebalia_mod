package rebalia.mod.dialogo.condiciones;

import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.dialogo.Menciones;

/** «murio: id_del_npc»: que ese NPC haya muerto y todavía nadie ocupe su lugar. */
public record Murio(String npc) implements Condicion {
    public static Condicion leer(Lectura lectura) {
        return new Murio(lectura.nombre("murio", Menciones.Tipo.NPC));
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        return contexto.murio(npc);
    }
}
