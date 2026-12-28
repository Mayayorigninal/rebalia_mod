package rebalia.mod.mente;

import java.util.ArrayList;
import java.util.List;

/**
 * Cómo le cayó a alguien una acción del menú, y por qué.
 *
 * @param razones de lo que más pesó a lo que menos, para quien administra
 */
public record Intento(AccionDelMenu accion, double puntos, AccionDelMenu.Fin fin, List<Razon> razones) {
    private static final double POR_CONFIANZA = 0.15;
    private static final double POR_MIEDO = -0.4;
    private static final double POR_ANIMO = 0.3;
    private static final double POR_REPETIR = -14;
    private static final double SER_PAREJA = 25;
    private static final double SUERTE = 8;
    /** Si ya dijo que no y le insisten el mismo día, le cae el doble de mal. */
    private static final double INSISTIR = 2;

    public record Razon(String cual, double cuanto) {
    }

    /**
     * Lo hace, y cambia lo que siente.
     *
     * @param mirones cuántos están viendo
     * @param azar    de 0 a 1
     * @return null si no se puede
     */
    public static Intento hacer(AccionDelMenu cual, Interior interior, int mirones, double azar) {
        if (!Permiso.puede(cual, interior)) {
            return null;
        }
        LoDicho dicho = interior.mente().dicho(interior.oyente());
        long hoy = interior.pueblo().calendario().de(interior.oyente()) / Calendario.DIA;
        int veces = dicho.veces(cual.id(), hoy);
        Intento sale = calcular(cual, interior, mirones, azar, veces);
        boolean insiste = dicho.seNego(cual.id());
        interior.mover(cambia(cual, sale.fin, insiste));
        String suceso = cual.deja().get(sale.fin);
        if (suceso != null) {
            interior.sentir(suceso);
        }
        if (cual.gusta() != 0) {
            interior.gusta(cual.gusta() * sale.fin.cuanto * (insiste && sale.fin.cuanto < 0 ? INSISTIR : 1));
        }
        dicho.anotar(cual.id(), hoy, sale);
        return sale;
    }

    /** Un insulto que le hizo gracia casi no duele; uno que le cayó mal, más de la cuenta. */
    private static Lazo.Cambia cambia(AccionDelMenu cual, AccionDelMenu.Fin fin, boolean insiste) {
        double cuanto = !cual.esMala() ? fin.cuanto : switch (fin) {
            case MUY_BIEN -> -0.1;
            case BIEN -> 0.2;
            case INCOMODO -> 0.8;
            case MAL -> 1.2;
        };
        Lazo.Cambia normal = cual.cambia().por(cuanto);
        double mas = insiste && fin.ordinal() >= AccionDelMenu.Fin.INCOMODO.ordinal() ? INSISTIR : 1;
        return new Lazo.Cambia(normal.carino() * mas, normal.confianza() * mas, normal.respeto(), 0);
    }

    static Intento calcular(AccionDelMenu cual, Interior interior, int mirones, double azar, int veces) {
        Mente suya = interior.mente();
        Lazo lazo = interior.lazo();
        List<Razon> razones = new ArrayList<>();
        razones.add(new Razon("la acción", cual.base()));
        razones.add(new Razon("el cariño", cual.quiere() * lazo.carino()));
        razones.add(new Razon("la confianza", POR_CONFIANZA * lazo.confianza()));
        razones.add(new Razon("el miedo", POR_MIEDO * lazo.miedo()));
        cual.inclina().forEach((nombre, cuanto) -> {
            Rasgo rasgo = Rasgo.conNombre(nombre);
            razones.add(new Razon(nombre, cuanto * (rasgo == null ? suya.caracter.inclina(nombre) : suya.caracter.inclina(rasgo))));
        });
        razones.add(new Razon("su ánimo", POR_ANIMO * suya.animo(interior.pueblo().calendario())));
        razones.add(new Razon("ya se lo hizo hoy", POR_REPETIR * veces));
        if (cual.grupo() == AccionDelMenu.Grupo.CARINO) {
            razones.add(new Razon("son pareja", lazo.es() == Parentesco.PAREJA ? SER_PAREJA : 0));
            razones.add(new Razon("hay gente", mirones == 0 ? 0 : -Math.max(0, 8 + 14 * suya.caracter.inclina("tradicion") + 8 * suya.caracter.inclina(Rasgo.NERVIOS))));
        }
        razones.add(new Razon("la suerte", (azar * 2 - 1) * SUERTE));
        razones.removeIf(una -> Math.abs(una.cuanto) < 0.5);
        double puntos = razones.stream().mapToDouble(Razon::cuanto).sum();
        razones.sort((a, b) -> Double.compare(Math.abs(b.cuanto), Math.abs(a.cuanto)));
        return new Intento(cual, puntos, AccionDelMenu.Fin.con(puntos), List.copyOf(razones));
    }
}
