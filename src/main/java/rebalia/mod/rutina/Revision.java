package rebalia.mod.rutina;

import java.util.ArrayList;
import java.util.List;
import rebalia.mod.datos.Actividad;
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
            ficha.jornadas().map(jornada -> revisar(ficha, jornada, datos)).filter(aviso -> aviso != null).forEach(avisos::add);
        }
        return avisos;
    }

    /** Lo primero que no alcanza a hacer ese día, o null. */
    private static Problema revisar(Ficha ficha, Ficha.Jornada jornada, Datos datos) {
        Tramo[] tramos = Planificador.ensayo(ficha, datos, jornada).tramos();
        for (int i = 0; i < tramos.length; i++) {
            int siguiente = i + 1 < tramos.length ? tramos[i + 1].inicio() : Hora.DIA;
            // El último paseo del día puede ser corto: nadie lo estaba esperando.
            boolean largo = tramos[i].paso().actividad() != Actividad.PASEAR && tramos[i].llegada() - tramos[i].inicio() > TOLERANCIA * 2;
            if (tramos[i].llegada() > Hora.DIA || largo && siguiente - tramos[i].llegada() < TOLERANCIA) {
                return new Problema(datos.archivoDelNpc(ficha.id()), 0, (jornada.dia() == null ? "" : "el día «" + jornada.dia().id() + "» ")
                        + "tarda " + (tramos[i].llegada() - tramos[i].inicio()) / 20 + " segundos en caminar a «"
                        + tramos[i].destino().nombre() + "» para " + tramos[i].actividad().nombre()
                        + " y casi no le queda tiempo de estar ahí", false);
            }
        }
        return null;
    }
}
