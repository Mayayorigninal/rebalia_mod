package rebalia.mod.mente;

import java.util.Map;

/**
 * Algo que se le suma al modo de ser de una persona por pertenecer a un grupo: su familia, su fe o, más adelante, su especie.
 * No se guarda con ella: se vuelve a sumar cada vez.
 *
 * @param rasgos  cuánto suma o resta a cada uno
 * @param valores cuánto suma o resta a lo que le importa
 */
public record Capa(Map<Rasgo, Double> rasgos, Map<String, Double> valores) {
    static final Capa NADA = new Capa(Map.of(), Map.of());

    Capa por(double cuanto) {
        return new Capa(Mapas.cambiar(rasgos, uno -> uno * cuanto), Mapas.cambiar(valores, uno -> uno * cuanto));
    }
}
