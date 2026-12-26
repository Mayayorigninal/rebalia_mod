package rebalia.mod.dialogo.condiciones;

import rebalia.mod.datos.Hora;
import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Lectura;

/** «hora: 6:00-12:00». También vale cruzar la medianoche, como «22:00-5:00». */
public record Horario(int desde, int hasta) implements Condicion {
    public static Condicion leer(Lectura lectura) {
        String texto = lectura.campos().textoObligatorio("hora");
        String[] partes = texto.split(" *- *", -1);
        int desde = Hora.aTicks(partes[0]);
        int hasta = partes.length == 2 ? Hora.aTicks(partes[1]) : -1;
        if (!texto.isEmpty() && (desde < 0 || hasta < 0)) {
            lectura.campos().error(lectura.campos().linea("hora"), "«hora» va de una hora a otra, como 6:00-12:00, y dice «"
                    + texto + "»");
        }
        return new Horario(desde, hasta);
    }

    @Override
    public boolean seCumple(Contexto contexto) {
        long hora = Math.floorMod(contexto.ahora().hora(), (long) Hora.DIA);
        return desde <= hasta ? hora >= desde && hora < hasta : hora >= desde || hora < hasta;
    }
}
