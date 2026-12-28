package rebalia.mod.charla;

import java.util.List;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.LectorDeRepertorio;
import rebalia.mod.dialogo.Origen;
import rebalia.mod.dialogo.Textos;
import rebalia.mod.dialogo.Trozo;
import rebalia.mod.poblacion.Vecino;

/** Dos NPCs platicando. Se corta si uno se va, se duerme o un jugador le habla. */
final class EntreVecinos {
    /** Lo que tarda uno en contestarle al otro. */
    private static final int RESPIRO = 10;

    /** Lo que toca decir en ese turno, según quién habla y quién escucha. */
    interface Linea {
        List<Trozo> decir(Vecino habla, Vecino escucha);
    }

    private final Vecino empieza;
    private final Vecino contesta;
    /** Con qué se recuerda para no repetirla. */
    private final String clave;
    private final List<Linea> lineas;
    private int turno;
    private int falta;

    EntreVecinos(Vecino empieza, Vecino contesta, String clave, List<Linea> lineas) {
        this.empieza = empieza;
        this.contesta = contesta;
        this.clave = clave;
        this.lineas = lineas;
    }

    /** Las líneas que alguien escribió en ese archivo. En {vecino} y {npc} van sus nombres. */
    static List<Linea> escritas(String archivo, List<String> textos, String chisme, Contexto contexto) {
        return textos.stream().<Linea>map(texto -> (habla, escucha) -> List.of(contexto.correcciones().trozo(Origen.de(archivo), texto, una ->
                Textos.llenar(Textos.poner(una, "chisme", chisme).replace(LectorDeRepertorio.VECINO, primerNombre(escucha))
                        .replace("{npc}", primerNombre(habla)), contexto)))).toList();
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
        if (turno == lineas.size()) {
            return false;
        }
        Vecino habla = turno % 2 == 0 ? empieza : contesta;
        Vecino escucha = turno % 2 == 0 ? contesta : empieza;
        falta = ambiente.decir(habla, escucha.cuerpo(), Red.Decir.CHARLA, turno == 0 ? clave : null, lineas.get(turno).decir(habla, escucha)) + RESPIRO;
        ambiente.ocupar(escucha, falta);
        turno++;
        return true;
    }

    /** Entre vecinos no se dicen el apellido. */
    private static String primerNombre(Vecino vecino) {
        return vecino.ficha().nombre().split(" ")[0];
    }
}
