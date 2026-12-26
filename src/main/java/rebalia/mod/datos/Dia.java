package rebalia.mod.datos;

import java.util.HashSet;
import java.util.Set;

/**
 * Un tipo de día, como el de mercado o el de descanso. Cada agenda dice qué cambia ese día.
 *
 * @param nombre       cómo lo ve la gente
 * @param cada         se repite cada tantos días; 0 si no se repite
 * @param empieza      el primero en que toca, si se repite
 * @param probabilidad de 0 a 100, qué tan seguido toca por suerte
 * @param cadaQuien    si la suerte de cada NPC es distinta, como al enfermarse
 * @param fechas       días sueltos en los que toca, como los que se anuncian con un comando
 */
public record Dia(String id, String archivo, String nombre, int cada, int empieza, double probabilidad, boolean cadaQuien,
                  Set<Long> fechas) {

    /** El número del día a esa hora, el mismo que enseña F3. Cambia al amanecer. */
    public static long numero(long hora) {
        return Math.floorDiv(hora, (long) Hora.DIA);
    }

    /** Siempre contesta lo mismo para el mismo día y el mismo NPC. */
    public boolean toca(long dia, String npc) {
        if (fechas.contains(dia) || cada > 0 && dia >= empieza && (dia - empieza) % cada == 0) {
            return true;
        }
        return probabilidad > 0 && Semilla.azar(cadaQuien ? id + "@" + npc : id, 17, dia).nextDouble() * 100 < probabilidad;
    }

    static Dia leer(String id, Campos campos) {
        String nombre = campos.texto("nombre", id);
        int cada = (int) campos.numero("cada", 0, 1, 10_000);
        int empieza = (int) campos.numero("empieza", cada, 0, 1_000_000);
        if (cada == 0 && campos.tiene("empieza")) {
            campos.error(campos.linea("empieza"), "a «empieza» le falta «cada», cada cuántos días se repite");
        }
        double probabilidad = campos.numero("probabilidad", 0, 0, 100);
        boolean cadaQuien = campos.siNo("cada_quien", false);
        if (cadaQuien && probabilidad == 0) {
            campos.error(campos.linea("cada_quien"), "a «cada_quien» le falta «probabilidad», de 0 a 100");
        }
        Set<Long> fechas = new HashSet<>();
        for (String fecha : campos.textos("fechas")) {
            if (fecha.matches("\\d{1,9}")) {
                fechas.add(Long.parseLong(fecha));
            } else {
                campos.error(campos.linea("fechas"), "«fechas» lleva números de día, como [40, 41], y dice «" + fecha + "»");
            }
        }
        campos.cerrar();
        return new Dia(id, campos.archivo(), nombre, cada, empieza, probabilidad, cadaQuien, Set.copyOf(fechas));
    }
}
