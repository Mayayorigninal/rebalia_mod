package rebalia.mod.caminos;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.joml.Vector3f;
import rebalia.mod.datos.Punto;

/** Pinta con partículas los caminos cercanos. Solo los ve quien los está marcando. */
final class Dibujo {
    private static final int CADA = 10;
    private static final int REVISAR_CADA = 40;
    private static final double SE_VE = 20;
    private static final DustParticleOptions LIBRE = color(0.2f, 1, 0.3f, 0.9f);
    private static final DustParticleOptions ORILLA = color(1, 1, 1, 0.7f);
    private static final DustParticleOptions ESTORBADO = color(1, 0.15f, 0.1f, 1.2f);
    private static final DustParticleOptions PUNTO = color(1, 0.8f, 0.1f, 1.6f);
    private static final DustParticleOptions GRABADO = color(0.3f, 0.8f, 1, 0.9f);

    private record Linea(Punto a, Punto b, boolean libre, double ancho) {
    }

    private final Sesion sesion;
    private final List<Linea> lineas = new ArrayList<>();
    private int ticks;

    Dibujo(Sesion sesion) {
        this.sesion = sesion;
    }

    private static DustParticleOptions color(float rojo, float verde, float azul, float tamano) {
        return new DustParticleOptions(new Vector3f(rojo, verde, azul), tamano);
    }

    /** Los caminos cambiaron: la próxima vez se revisan todos de nuevo. */
    void olvidar() {
        ticks = 0;
    }

    void tick(ServerPlayer jugador) {
        if (ticks % REVISAR_CADA == 0) {
            revisar(jugador);
        }
        if (ticks++ % CADA != 0) {
            return;
        }
        for (Linea linea : lineas) {
            linea(jugador, linea.a, linea.b, 0, linea.libre ? LIBRE : ESTORBADO);
            if (linea.ancho > 0) {
                linea(jugador, linea.a, linea.b, linea.ancho / 2, ORILLA);
                linea(jugador, linea.a, linea.b, -linea.ancho / 2, ORILLA);
            }
        }
        for (Punto punto : sesion.datos().caminos().puntos()) {
            if (seVe(jugador, punto)) {
                particula(jugador, PUNTO, punto.x(), punto.y() + 0.7, punto.z());
                particula(jugador, PUNTO, punto.x(), punto.y() + 1.1, punto.z());
            }
        }
        if (sesion.trazo() != null) {
            sesion.trazo().huellas().stream().skip(Math.max(0, sesion.trazo().huellas().size() - 60))
                    .forEach(huella -> particula(jugador, GRABADO, huella.x(), huella.y() + 0.2, huella.z()));
        }
        Punto cerca = sesion.datos().caminos().cercano(Sesion.mundo(jugador), jugador.getX(), jugador.getY(),
                jugador.getZ(), 2);
        boolean graba = sesion.trazo() != null;
        jugador.displayClientMessage(Component.literal((graba ? "● Grabando" : sesion.archivo())
                + (cerca == null ? "" : "   Aquí: " + cerca.nombre()))
                .withStyle(graba ? ChatFormatting.RED : ChatFormatting.GREEN), true);
    }

    private void revisar(ServerPlayer jugador) {
        lineas.clear();
        for (Punto[] tramo : sesion.datos().caminos().tramos()) {
            if (seVe(jugador, tramo[0]) || seVe(jugador, tramo[1])) {
                lineas.add(new Linea(tramo[0], tramo[1], Sesion.seCamina(jugador, tramo[0], tramo[1]),
                        sesion.datos().caminos().ancho(tramo[0].nombre(), tramo[1].nombre())));
            }
        }
    }

    private static boolean seVe(ServerPlayer jugador, Punto punto) {
        return punto.mundo().equals(Sesion.mundo(jugador))
                && jugador.distanceToSqr(punto.x(), punto.y(), punto.z()) < SE_VE * SE_VE;
    }

    /** @param aLaDerecha cuántos bloques corrida, para pintar las orillas */
    private static void linea(ServerPlayer jugador, Punto a, Punto b, double aLaDerecha, DustParticleOptions color) {
        double largo = Math.max(1e-6, Math.hypot(b.x() - a.x(), b.z() - a.z()));
        double x = -(b.z() - a.z()) / largo * aLaDerecha;
        double z = (b.x() - a.x()) / largo * aLaDerecha;
        int pasos = Math.max(1, (int) (a.distancia(b) * 1.5));
        for (int i = 1; i < pasos; i++) {
            double parte = (double) i / pasos;
            particula(jugador, color, a.x() + (b.x() - a.x()) * parte + x, a.y() + (b.y() - a.y()) * parte + 0.2,
                    a.z() + (b.z() - a.z()) * parte + z);
        }
    }

    private static void particula(ServerPlayer jugador, DustParticleOptions color, double x, double y, double z) {
        jugador.serverLevel().sendParticles(jugador, color, true, x, y, z, 1, 0, 0, 0, 0);
    }
}
