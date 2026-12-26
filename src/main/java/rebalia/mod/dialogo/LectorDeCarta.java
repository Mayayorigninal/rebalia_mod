package rebalia.mod.dialogo;

import java.util.List;
import java.util.Set;
import rebalia.mod.datos.Campos;
import rebalia.mod.datos.Nodo;
import rebalia.mod.dialogo.acciones.Abrir;

/** Lee un archivo de cartas/. */
public final class LectorDeCarta {
    private static final Set<String> HUECOS = Set.of("jugador", "npc", "monedas");

    private LectorDeCarta() {
    }

    public static Carta leer(String id, Campos campos) {
        var menciones = new Menciones();
        String de = campos.texto("de", null);
        String asunto = Textos.revisar(campos.textoObligatorio("asunto"), campos.linea("asunto"), campos, menciones, HUECOS);
        String texto = Textos.revisar(campos.textoObligatorio("texto").strip(), campos.linea("texto"), campos, menciones, HUECOS);
        Nodo nodo = campos.nodo("hacer");
        List<Accion> hacer = nodo == null ? List.of() : Acciones.leer(campos, nodo, menciones);
        if (hacer.stream().anyMatch(una -> una.pide() != null || una instanceof Abrir)) {
            campos.error(campos.linea("hacer"), "una carta puede dar, pagar o iniciar una misión, pero no «cobrar», «quitar» ni «abrir»: "
                    + "quien la lee no está con el NPC. Hazlo en su diálogo");
        }
        campos.cerrar();
        return new Carta(id, campos.archivo(), de, asunto, texto, hacer, menciones);
    }
}
