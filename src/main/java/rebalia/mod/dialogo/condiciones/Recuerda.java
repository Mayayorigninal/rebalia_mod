package rebalia.mod.dialogo.condiciones;

import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Espera;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.dialogo.Memoria;
import rebalia.mod.dialogo.Menciones;
import rebalia.mod.dialogo.Recuerdo;
import rebalia.mod.dialogo.Textos;

/**
 * «recuerda: clave»: que se haya anotado. Con «hace», que haya pasado ese tiempo desde entonces; con «minimo»
 * o «maximo» se compara el número, y lo que no se recuerda vale 0.
 */
public record Recuerda(String clave, Espera hace, double minimo, double maximo, boolean deTodos) implements Condicion {
    public static Condicion leer(Lectura lectura) {
        return new Recuerda(lectura.clave("recuerda", Menciones.Tipo.LEE), lectura.espera("hace"),
                lectura.campos().numero("minimo", Double.NaN, -1e15, 1e15),
                lectura.campos().numero("maximo", Double.NaN, -1e15, 1e15), lectura.esParaTodos());
    }

    /** Que nunca se haya anotado o, con «cada», que ya haya pasado ese tiempo. */
    public static Condicion quePuedaRepetirse(String clave, Espera cada) {
        Condicion yaPaso = new Recuerda(clave, cada, Double.NaN, Double.NaN, false);
        Condicion nunca = new No(new Recuerda(clave, null, Double.NaN, Double.NaN, false));
        return cada == null ? nunca : contexto -> nunca.seCumple(contexto) || yaPaso.seCumple(contexto);
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        Memoria memoria = deTodos ? contexto.memoriaDeTodos() : contexto.memoria();
        String cual = Textos.clave(clave, contexto);
        Recuerdo recuerdo = memoria.buscar(cual);
        if (hace != null && (recuerdo == null || !hace.yaPaso(recuerdo.cuando(), contexto.ahora()))) {
            return false;
        }
        if (Double.isNaN(minimo) && Double.isNaN(maximo)) {
            return recuerdo != null;
        }
        long valor = memoria.valor(cual);
        return !(valor < minimo) && !(valor > maximo);
    }
}
