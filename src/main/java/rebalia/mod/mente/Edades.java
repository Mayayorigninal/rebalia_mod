package rebalia.mod.mente;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Quién es mayor de edad. De aquí depende con quién se puede coquetear, casarse o tener hijos, y por eso ante cualquier duda
 * la respuesta es que no. No hay ajuste ni archivo que cambie estas reglas.
 */
public final class Edades {
    public static final int ADULTO = 18;
    /** Un cuerpo de menos que esto, siendo 1 lo normal, es de niño, diga lo que diga su archivo. */
    private static final double CUERPO_DE_ADULTO = 0.88;
    private static final Pattern DE_NINO = Pattern.compile("\\b(niñ[oa]s?|bebé|beb[aeo]|nen[ea]|chiquill[oa]|huérfan[oa]|crí[oa]|infante|adolescente|menor)\\b",
            Pattern.UNICODE_CHARACTER_CLASS);

    private Edades() {
    }

    /**
     * @param titulo      lo que se lee bajo su nombre
     * @param tienePadres si en sus lazos dice que alguien es su padre o su madre
     */
    public static boolean esAdulto(Alma alma, double estatura, String nombre, String titulo, boolean tienePadres) {
        if (estatura < CUERPO_DE_ADULTO || alma.voz() == Voz.NINO || DE_NINO.matcher((nombre + " " + titulo).toLowerCase(Locale.ROOT)).find()) {
            return false;
        }
        // Un hijo ya grande existe, pero hay que decir su edad.
        return alma.edad() < 0 ? !tienePadres : alma.edad() >= ADULTO;
    }
}
