package rebalia.mod.dialogo;

import java.util.List;

/**
 * Una carta que un NPC puede mandar, de cartas/.
 *
 * @param de    quién la firma, o null si es quien la manda
 * @param hacer lo que pasa la primera vez que se lee
 */
public record Carta(String id, String archivo, String de, String asunto, String texto, List<Accion> hacer, Menciones menciones)
        implements Escrito {
    /** Hace lo suyo. Devuelve por qué no se pudo todavía, o null si se hizo. */
    public String recibir(Contexto contexto) {
        if (Acciones.pasanDelTope(hacer, contexto)) {
            return "Trae dinero, pero hoy los NPCs ya no te pueden pagar más. Vuelve a abrirla mañana";
        }
        Acciones.hacer(hacer, contexto);
        return null;
    }
}
