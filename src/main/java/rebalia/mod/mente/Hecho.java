package rebalia.mod.mente;

import java.util.List;
import java.util.Map;

/**
 * Una clase de cosa que puede pasar, como «golpe» o «regalo», y qué se siente cuando pasa.
 *
 * @param fuerza    qué tan grave o importante es, de 0 a 100
 * @param emociones las que puede causarle a quien le pasó, según su carácter. Lo que sienten los demás sale de {@link Sentir}
 * @param aprecio   cuánto cambia lo que siente por quien lo hizo, de -100 a 100
 * @param dano      cuánto le hace a quien le pasó, de -1, un gran bien, a 1, lo peor
 * @param valores   a qué toca: positivo si quien valora eso lo aprueba, negativo si lo reprueba
 * @param violento  si da miedo verlo
 * @param dura      días en que el recuerdo baja a la mitad
 * @param seCuenta  qué tanto se cuenta de boca en boca, de 0 a 1
 * @param imborrable si se recuerda toda la vida
 * @param cansa     si repetirlo cada vez emociona menos, como el mismo regalo
 * @param perdona   qué parte se borra de lo malo que recordaba de quien lo hizo, de 0 a 1
 */
public record Hecho(String id, double fuerza, List<Causa> emociones, double aprecio, double dano, Map<String, Double> valores, boolean violento,
                    double dura, double seCuenta, boolean imborrable, boolean cansa, double perdona, Relato relato) {
    /**
     * Una emoción que puede causar.
     *
     * @param subeCon con qué rasgo se siente más, o null
     * @param bajaCon con cuál se siente menos, o null
     */
    public record Causa(Emocion emocion, double peso, Rasgo subeCon, Rasgo bajaCon) {
        double en(Caracter caracter) {
            return peso * (subeCon == null ? 1 : caracter.fuerza(subeCon)) * (bajaCon == null ? 1 : 2 - caracter.fuerza(bajaCon));
        }
    }

    /**
     * Cómo se cuenta, según quién lo hizo y a quién le pasó. Son pedazos que siguen a «porque»: «porque me pegaste».
     *
     * @param aTi          se lo hizo quien escucha
     * @param deOtro       se lo hizo otro, o nadie
     * @param loQueHiciste quien escucha se lo hizo a alguien más; una, o cuatro de menos a más exagerada
     * @param chisme       otro se lo hizo a alguien más; igual
     */
    public record Relato(String aTi, String deOtro, List<String> loQueHiciste, List<String> chisme) {
        /** Con esa exageración, o como fue si no hay más que una manera de decirlo. */
        static String en(List<String> grados, int grado) {
            return grados.size() == 1 ? grados.getFirst() : grados.get(Math.min(grado, grados.size() - 1));
        }
    }

    public boolean esChisme() {
        return seCuenta > 0;
    }
}
