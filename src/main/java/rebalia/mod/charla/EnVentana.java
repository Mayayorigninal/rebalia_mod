package rebalia.mod.charla;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import rebalia.mod.dialogo.Conversacion;
import rebalia.mod.poblacion.Vecino;

/** Manda cada turno a la computadora del jugador, que lo dibuja en su ventana. */
final class EnVentana implements Pantalla {
    private final Charla charla;

    EnVentana(Charla charla) {
        this.charla = charla;
    }

    @Override
    public void mostrar(Conversacion.Turno turno) {
        List<Red.Hablante> hablantes = new ArrayList<>();
        List<Red.Frase> frases = new ArrayList<>();
        for (Conversacion.Dicho dicho : turno.dichos()) {
            Red.Hablante hablante = hablante(dicho);
            if (!hablantes.contains(hablante)) {
                hablantes.add(hablante);
            }
            frases.add(new Red.Frase(hablantes.indexOf(hablante), Formato.leer(dicho.partes(), charla.jugador.registryAccess())));
        }
        List<Red.Opcion> opciones = turno.respuestas().stream().map(respuesta -> new Red.Opcion(respuesta.opcion(),
                Formato.leer(respuesta.texto()), Optional.ofNullable(charla.motivo(respuesta)))).toList();
        List<Red.Accion> acciones = turno.acciones().stream().map(una -> new Red.Accion(una.numero(), una.id(), una.grupo().ordinal(),
                Formato.leer(una.nombre()), Optional.ofNullable(una.motivo()).map(Formato::leer))).toList();
        PacketDistributor.sendToPlayer(charla.jugador, new Red.Mostrar(turno.numero(), hablantes, frases, opciones, acciones));
    }

    private Red.Hablante hablante(Conversacion.Dicho dicho) {
        Vecino quien = charla.quienDice(dicho);
        if (quien == null) {
            return new Red.Hablante(charla.nombre(dicho), "", Optional.empty());
        }
        return new Red.Hablante(quien.ficha().nombre(), quien.ficha().titulo(), Optional.of(quien.ficha().apariencia()));
    }

    @Override
    public void terminar(ServerPlayer jugador) {
        PacketDistributor.sendToPlayer(jugador, new Red.Terminar());
    }
}
