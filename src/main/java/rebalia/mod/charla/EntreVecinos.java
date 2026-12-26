package rebalia.mod.charla;

import java.util.List;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.LectorDeRepertorio;
import rebalia.mod.dialogo.Repertorio;
import rebalia.mod.dialogo.Textos;
import rebalia.mod.poblacion.Vecino;

/** Dos NPCs platicando. Se corta si uno se va, se duerme o un jugador le habla. */
final class EntreVecinos {
    /** Lo que tarda uno en contestarle al otro. */
    private static final int RESPIRO = 10;

    private final Vecino empieza;
    private final Vecino contesta;
    private final Repertorio.Platica platica;
    private final Contexto contexto;
    private int turno;
    private int falta;

    EntreVecinos(Vecino empieza, Vecino contesta, Repertorio.Platica platica, Contexto contexto) {
        this.empieza = empieza;
        this.contesta = contesta;
        this.platica = platica;
        this.contexto = contexto;
    }

    List<Vecino> vecinos() {
        return List.of(empieza, contesta);
    }

    /** Se llama cada {@link Ambiente#CADA} ticks. Devuelve false cuando ya terminó. */
    boolean sigue(Ambiente ambiente) {
        if (!Ambiente.puedenPlaticar(empieza, contesta) || !Ambiente.estaDespierto(empieza) || !Ambiente.estaDespierto(contesta)
                || empieza.oyente() != null || contesta.oyente() != null || !ambiente.hayQuienOiga(empieza.cuerpo())) {
            return false;
        }
        falta -= Ambiente.CADA;
        if (falta > 0) {
            return true;
        }
        if (turno == platica.lineas().size()) {
            return false;
        }
        Vecino habla = turno % 2 == 0 ? empieza : contesta;
        Vecino escucha = turno % 2 == 0 ? contesta : empieza;
        String texto = Textos.llenar(platica.lineas().get(turno).replace(LectorDeRepertorio.VECINO, primerNombre(escucha))
                .replace("{npc}", primerNombre(habla)), contexto);
        falta = ambiente.decir(habla, escucha.cuerpo(), Red.Decir.CHARLA, turno == 0 ? platica.clave() : null, texto) + RESPIRO;
        ambiente.ocupar(escucha, falta);
        turno++;
        return true;
    }

    /** Entre vecinos no se dicen el apellido. */
    private static String primerNombre(Vecino vecino) {
        return vecino.ficha().nombre().split(" ")[0];
    }
}
