package rebalia.mod.datos;

/** Pasa de la hora del reloj a los ticks de Minecraft, donde el día empieza a las 6:00 y dura 24000. */
public final class Hora {
    public static final int DIA = 24000;

    private Hora() {
    }

    /** «6:30» es 500. Devuelve -1 si no es una hora. */
    public static int aTicks(String texto) {
        if (!texto.matches("([01]?\\d|2[0-3]):[0-5]\\d")) {
            return -1;
        }
        String[] partes = texto.split(":");
        int minutos = Integer.parseInt(partes[0]) * 60 + Integer.parseInt(partes[1]);
        return Math.floorMod(minutos - 6 * 60, 24 * 60) * DIA / (24 * 60);
    }

    /** 500 es «6:30». */
    public static String deTicks(long ticks) {
        long minutos = (Math.floorMod(ticks, (long) DIA) * 24 * 60 / DIA + 6 * 60) % (24 * 60);
        return String.format("%d:%02d", minutos / 60, minutos % 60);
    }

    public static int minutosATicks(double minutos) {
        return (int) Math.round(minutos * DIA / (24 * 60));
    }
}
