package rebalia.mod.dialogo.acciones;

import rebalia.mod.dialogo.Accion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.dialogo.Memoria;
import rebalia.mod.dialogo.Menciones;
import rebalia.mod.dialogo.Textos;

/** «anotar: clave»: el NPC lo recordará. Con «valor» guarda ese número, y con «sumar» se lo agrega al que había. */
public record Anotar(String clave, long valor, boolean suma, boolean deTodos) implements Accion {
    public static Accion leer(Lectura lectura) {
        String clave = lectura.clave("anotar", Menciones.Tipo.ANOTA);
        double valor = lectura.campos().numero("valor", 1, -1e15, 1e15);
        boolean suma = lectura.campos().tiene("sumar");
        if (suma && lectura.campos().tiene("valor")) {
            lectura.campos().error(lectura.campos().linea("sumar"), "usa «valor» o «sumar», no los dos");
        }
        return new Anotar(clave, (long) lectura.campos().numero("sumar", valor, -1e15, 1e15), suma, lectura.esParaTodos());
    }

    @Override
    public void hacer(Contexto contexto) {
        Memoria memoria = deTodos ? contexto.memoriaDeTodos() : contexto.memoria();
        String cual = Textos.clave(clave, contexto);
        memoria.anotar(cual, suma ? memoria.valor(cual) + valor : valor, contexto.ahora());
    }
}
