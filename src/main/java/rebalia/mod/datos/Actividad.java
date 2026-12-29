package rebalia.mod.datos;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Lo que un NPC hace al llegar a un lugar. El orden no debe cambiar: viaja por la red como número. */
public enum Actividad {
    ESPERAR, TRABAJAR, PASEAR, SENTARSE, COMER, DORMIR;

    private static final Actividad[] TODAS = values();

    /** Como se escribe en los archivos. */
    public String nombre() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Si la hace en una silla o en una cama, cuando hay. */
    public boolean usaMueble() {
        return this == SENTARSE || this == COMER || this == DORMIR;
    }

    public static Actividad conNombre(String nombre) {
        return Arrays.stream(TODAS).filter(una -> una.nombre().equals(nombre)).findFirst().orElse(null);
    }

    public static Actividad conNumero(int numero) {
        return numero >= 0 && numero < TODAS.length ? TODAS[numero] : ESPERAR;
    }

    public static List<String> nombres() {
        return Arrays.stream(TODAS).map(Actividad::nombre).toList();
    }
}
