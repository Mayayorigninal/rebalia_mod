package rebalia.mod.celular;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import rebalia.mod.casas.Casa;
import rebalia.mod.casas.Mueble;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Ficha;
import rebalia.mod.datos.Problema;
import rebalia.mod.datos.Punto;
import rebalia.mod.entidad.Terreno;
import rebalia.mod.mapeo.Reconocedor;
import rebalia.mod.mente.Alma;
import rebalia.mod.poblacion.Archivador;
import rebalia.mod.poblacion.Poblacion;

/** Lo que conviene arreglar: lo que dicen los archivos y lo que se ve en el mundo, solo donde ya está cargado. */
final class Revisor {
    private static final int CALLES_CERCA = 48;
    private static final int MAXIMO = 100;

    private final List<RedDelCelular.Aviso> avisos = new ArrayList<>();
    private final ServerPlayer jugador;
    private final ServerLevel nivel;
    private final Datos datos;
    private final String mundo;

    private Revisor(ServerPlayer jugador, Poblacion poblacion) {
        this.jugador = jugador;
        this.nivel = jugador.serverLevel();
        this.datos = poblacion.datos();
        this.mundo = nivel.dimension().location().toString();
    }

    static List<RedDelCelular.Aviso> avisos(ServerPlayer jugador, Poblacion poblacion) {
        var revisor = new Revisor(jugador, poblacion);
        for (Problema problema : Archivador.ultimos()) {
            revisor.avisos.add(new RedDelCelular.Aviso(problema.toString(), problema.archivo(), "", problema.grave()));
        }
        revisor.datos.casas().todas().values().stream().filter(casa -> casa.mundo().equals(revisor.mundo)).forEach(revisor::casa);
        revisor.sinCama();
        revisor.calles();
        revisor.avisos.sort(Comparator.comparing((RedDelCelular.Aviso uno) -> !uno.grave()));
        return revisor.avisos.size() <= MAXIMO ? revisor.avisos : List.copyOf(revisor.avisos.subList(0, MAXIMO));
    }

    private void avisar(String texto, String archivo, Casa.Lugar donde) {
        int bloques = (int) Math.sqrt(jugador.distanceToSqr(donde.x(), donde.y(), donde.z()));
        avisos.add(new RedDelCelular.Aviso(texto, archivo, "a " + bloques + " bloques", false));
    }

    private void casa(Casa casa) {
        int sinCama = faltan(casa.camas(), Mueble.Tipo.CAMA);
        if (sinCama > 0) {
            avisar("En " + casa.nombre() + (sinCama == 1 ? " ya no está una cama" : " ya no están " + sinCama + " camas") + ". Tómale otra foto a la puerta",
                    casa.archivo(), casa.puertas().isEmpty() ? casa.camas().getFirst().en() : casa.puertas().getFirst().en());
        }
        for (Casa.Sitio puerta : casa.puertas()) {
            BlockPos lugar = BlockPos.containing(puerta.en().x(), puerta.en().y() + 0.1, puerta.en().z());
            if (nivel.isLoaded(lugar) && !nivel.getBlockState(lugar).isAir()) {
                Mueble ahi = Reconocedor.queEs(nivel, lugar);
                if ((ahi == null || !ahi.esPuerta()) && !Terreno.cabe(nivel, puerta.en().x(), puerta.en().y(), puerta.en().z())) {
                    avisar("La puerta de " + casa.nombre() + " está tapada", casa.archivo(), puerta.en());
                }
            }
        }
    }

    /** De cuántos lugares ya no hay ese mueble cerca. */
    private int faltan(List<Casa.Sitio> sitios, Mueble.Tipo tipo) {
        int faltan = 0;
        for (Casa.Sitio sitio : sitios) {
            BlockPos lugar = BlockPos.containing(sitio.en().x(), sitio.en().y() + 0.1, sitio.en().z());
            if (nivel.isLoaded(lugar) && BlockPos.betweenClosedStream(lugar.offset(-1, -1, -1), lugar.offset(1, 1, 1)).noneMatch(otro -> {
                Mueble ahi = nivel.isLoaded(otro) ? Reconocedor.queEs(nivel, otro) : null;
                return ahi != null && ahi.tipo() == tipo;
            })) {
                faltan++;
            }
        }
        return faltan;
    }

    /** Un vecino con mente que no duerme en ningún lado. Los de propósito pueden estar siempre en su puesto. */
    private void sinCama() {
        for (Ficha ficha : datos.fichas().values()) {
            if (ficha.alma().tipo() == Alma.Tipo.ALDEANO && ficha.todosLosPasos().noneMatch(paso -> paso.actividad() == Actividad.DORMIR)) {
                avisos.add(new RedDelCelular.Aviso(ficha.nombre() + " no duerme nunca. Agrega «dormir» a su agenda", datos.archivoDelNpc(ficha.id()), "", false));
            }
        }
    }

    private void calles() {
        for (Punto[] tramo : datos.caminos().tramos()) {
            Punto a = tramo[0];
            Punto b = tramo[1];
            if (a.mundo().equals(mundo) && jugador.distanceToSqr(a.x(), a.y(), a.z()) < CALLES_CERCA * CALLES_CERCA
                    && jugador.distanceToSqr(b.x(), b.y(), b.z()) < CALLES_CERCA * CALLES_CERCA
                    && !Terreno.seCamina(nivel, a.x(), a.y(), a.z(), b.x(), b.y(), b.z())) {
                avisar("Algo estorba en la calle entre «" + a.nombre() + "» y «" + b.nombre() + "»", datos.archivoDelPunto(a.nombre()),
                        new Casa.Lugar(a.x(), a.y(), a.z()));
            }
        }
    }
}
