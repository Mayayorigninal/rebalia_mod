package rebalia.mod.rutina;

import java.util.ArrayList;
import java.util.List;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Ficha;
import rebalia.mod.datos.Hora;
import rebalia.mod.datos.Problema;

/** Busca rutinas que se pueden cargar pero no se alcanzan a cumplir. */
public final class Revision {
    /** Llegar tarde unos minutos de juego es normal; más que esto ya es un error de la agenda. */
    private static final int TOLERANCIA = Hora.minutosATicks(60);

    private Revision() {
    }

    public static List<Problema> avisos(Datos datos) {
        List<Problema> avisos = new ArrayList<>();
        for (Ficha ficha : datos.fichas().values()) {
            Plan plan = Planificador.planear(ficha, datos.caminos(), datos.puestos(), 0, 1);
            Tramo[] tramos = plan.tramos();
            for (int i = 0; i < tramos.length; i++) {
                int siguiente = i + 1 < tramos.length ? tramos[i + 1].inicio() : Hora.DIA;
                boolean largo = tramos[i].llegada() - tramos[i].inicio() > TOLERANCIA * 2;
                if (tramos[i].llegada() > Hora.DIA || largo && siguiente - tramos[i].llegada() < TOLERANCIA) {
                    avisos.add(new Problema("npcs/" + ficha.id(), 0, "tarda " + (tramos[i].llegada() - tramos[i].inicio()) / 20
                            + " segundos en caminar a «" + tramos[i].destino().nombre() + "» para "
                            + tramos[i].actividad().nombre() + " y casi no le queda tiempo de estar ahí", false));
                    break;
                }
            }
        }
        return avisos;
    }
}
