package rebalia.mod.rutina;

import rebalia.mod.datos.Ficha;
import rebalia.mod.datos.Punto;

/** Lo que se lee bajo el nombre de un NPC: «Panadera, va a comer». */
public final class QueHace {
    private QueHace() {
    }

    /** @param camina si todavía va en camino */
    public static String de(Ficha ficha, Tramo tramo, boolean camina) {
        return juntar(ficha, camina ? enCamino(tramo) : enSuLugar(tramo));
    }

    /** Su título y eso que hace, o solo uno de los dos. */
    public static String juntar(Ficha ficha, String hace) {
        if (ficha.titulo().isEmpty()) {
            return hace.isEmpty() ? "" : Character.toUpperCase(hace.charAt(0)) + hace.substring(1);
        }
        return hace.isEmpty() ? ficha.titulo() : ficha.titulo() + ", " + hace;
    }

    private static String enCamino(Tramo tramo) {
        if (tramo.refugio()) {
            return "busca dónde resguardarse";
        }
        String rumbo = tramo.destino().seLlama() == null ? null : "rumbo a " + tramo.destino().seLlama();
        return switch (tramo.actividad()) {
            case DORMIR -> "va a dormir";
            case COMER -> "va a comer";
            case TRABAJAR -> "va a trabajar";
            case SENTARSE -> rumbo == null ? "va a descansar" : alEspanol(rumbo);
            case PASEAR -> rumbo == null ? "paseando" : alEspanol(rumbo);
            case ESPERAR -> rumbo == null ? "va de camino" : alEspanol(rumbo);
        };
    }

    private static String enSuLugar(Tramo tramo) {
        if (tramo.refugio()) {
            return "espera a que deje de llover";
        }
        if (tramo.paso().haciendo() != null) {
            return tramo.paso().haciendo();
        }
        return switch (tramo.actividad()) {
            case DORMIR -> "durmiendo";
            case COMER -> "comiendo";
            case SENTARSE -> "descansando";
            case TRABAJAR -> tramo.paso().faena().haciendo();
            case PASEAR -> "paseando" + en(tramo.destino());
            case ESPERAR -> tramo.destino().seLlama() == null ? "" : en(tramo.destino()).strip();
        };
    }

    private static String en(Punto lugar) {
        return lugar.seLlama() == null ? "" : " en " + lugar.seLlama();
    }

    /** «Rumbo a el muelle» se dice «rumbo al muelle». */
    private static String alEspanol(String texto) {
        return texto.replaceFirst("^rumbo a [eE]l ", "rumbo al ");
    }
}
