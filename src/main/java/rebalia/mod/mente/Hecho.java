package rebalia.mod.mente;

import java.util.List;
import java.util.Set;

/**
 * Una clase de cosa que puede pasar, como «golpe» o «regalo», y qué se siente cuando pasa.
 *
 * @param fuerza       de 0 a 100, para quien le pasó
 * @param testigos     cuánto de eso siente quien lo vio, de 0 a 1
 * @param emociones    las que puede causar; gana una según el carácter
 * @param aprecio      cuánto cambia lo que siente por quien lo hizo, de -100 a 100
 * @param dura         días en que el recuerdo baja a la mitad
 * @param seCuenta     qué tanto se cuenta de boca en boca, de 0 a 1
 * @param segunCarino  si duele según cuánto se quiere a la víctima, como una muerte
 * @param toca         a quién le importa más
 * @param perdona      qué parte se borra de lo malo que recordaba de quien lo hizo, de 0 a 1
 * @param cansa        si repetirlo cada vez emociona menos, como el mismo regalo
 */
public record Hecho(String id, double fuerza, double testigos, List<Causa> emociones, double aprecio, double dura, double seCuenta,
                    boolean segunCarino, Set<Importa> toca, boolean cansa, double perdona, Relato relato) {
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
     * @param aTi         se lo hizo quien escucha
     * @param deOtro      se lo hizo otro, o nadie
     * @param loQueHiciste quien escucha se lo hizo a alguien más
     * @param chisme      otro se lo hizo a alguien más
     */
    public record Relato(String aTi, String deOtro, String loQueHiciste, String chisme) {
    }

    public boolean esChisme() {
        return seCuenta > 0;
    }
}
