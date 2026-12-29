package rebalia.mod.entidad;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import rebalia.mod.poblacion.Vecino;

/**
 * Cómo le hace quien camina para no pasar por encima de otro vecino. Mira hacia dónde va cada quien y dónde estarán en
 * un momento: a quien está parado, viene de frente o va más lento lo rodea, y en un cruce uno de los dos espera.
 * Siempre cede uno solo de cada pareja, así que nunca se quedan los dos esperando.
 */
final class Cortesia {
    private static final double VE = 3.5;
    /** Qué tan cerca pueden pasar uno del otro. */
    private static final double ESPACIO = 0.75;
    private static final double PEGADOS = 1.1;
    /** Con cuántos ticks de anticipación. */
    private static final int ANTES = 25;
    private static final int MUY_PRONTO = 12;

    /**
     * Lo que conviene hacer ahora.
     *
     * @param freno   de 0 a 1, qué tanto de su paso lleva
     * @param rodear  a quién rodear, o null
     */
    record Consejo(double freno, NpcEntity rodear) {
        static final Consejo SEGUIR = new Consejo(1, null);
    }

    private Cortesia() {
    }

    static Consejo consejo(NpcEntity npc, Vecino vecino, Vec3 paso) {
        double freno = 1;
        NpcEntity rodear = null;
        double masCerca = VE * VE;
        double largo = paso.horizontalDistance();
        if (largo < 1e-4) {
            return Consejo.SEGUIR;
        }
        for (Vecino alguien : vecino.poblacion().vecinos()) {
            NpcEntity otro = alguien.cuerpo();
            if (otro == null || otro == npc || otro.level() != npc.level() || otro.estaSentado() || otro.isSleeping()) {
                continue;
            }
            double dx = otro.getX() - npc.getX();
            double dz = otro.getZ() - npc.getZ();
            double cuadrado = dx * dx + dz * dz;
            if (cuadrado > VE * VE || Math.abs(otro.getY() - npc.getY()) > 1.5) {
                continue;
            }
            Vec3 suyo = otro.caminante().paso();
            double vx = suyo.x - paso.x;
            double vz = suyo.z - paso.z;
            double rapidez = vx * vx + vz * vz;
            double cuando = rapidez < 1e-6 ? 0 : -(dx * vx + dz * vz) / rapidez;
            boolean delante = dx * paso.x + dz * paso.z > 0;
            if (cuando <= 0 || cuando > ANTES || Math.hypot(dx + vx * cuando, dz + vz * cuando) >= ESPACIO) {
                if (delante && cuadrado < ESPACIO * ESPACIO && suyo.dot(paso) > 0) {
                    // Van encimados y al mismo paso: uno se queda un poco atrás.
                    freno = Math.min(freno, 0.6);
                }
                continue;
            }
            double suLargo = suyo.horizontalDistance();
            double parecido = suLargo < 1e-4 ? -1 : suyo.dot(paso) / (suLargo * largo);
            if (parecido < -0.5 || parecido > 0.6) {
                if (delante && cuadrado < masCerca) {
                    masCerca = cuadrado;
                    rodear = otro;
                }
                if (delante && parecido > 0.6 && cuadrado < PEGADOS * PEGADOS) {
                    // Lo está rebasando: que no lo pise mientras se hace a un lado.
                    freno = Math.min(freno, Math.max(0.5, suLargo / largo));
                }
            } else if (cede(npc, otro)) {
                freno = Math.min(freno, cuando < MUY_PRONTO ? 0 : 0.4);
            }
        }
        return freno == 1 && rodear == null ? Consejo.SEGUIR : new Consejo(freno, rodear);
    }

    /** De los dos, espera quien va mejor de tiempo. Si van parecido, siempre el mismo. */
    private static boolean cede(NpcEntity npc, NpcEntity otro) {
        double diferencia = otro.caminante().atraso() - npc.caminante().atraso();
        return Math.abs(diferencia) > 2 ? diferencia > 0 : npc.getId() > otro.getId();
    }

    /** El jugador que le estorba, a menos de esa distancia hacia el frente y hacia los lados, o null. */
    static Player jugadorDelante(NpcEntity npc, double alFrente, double aLosLados) {
        double frenteX = -Mth.sin(npc.getYRot() * Mth.DEG_TO_RAD);
        double frenteZ = Mth.cos(npc.getYRot() * Mth.DEG_TO_RAD);
        for (Player jugador : npc.level().players()) {
            double dx = jugador.getX() - npc.getX();
            double dz = jugador.getZ() - npc.getZ();
            double deFrente = dx * frenteX + dz * frenteZ;
            double deLado = Math.abs(dx * frenteZ - dz * frenteX);
            if (deFrente > 0 && deFrente < alFrente && deLado < aLosLados && !jugador.isSpectator()
                    && Math.abs(jugador.getY() - npc.getY()) < 1.5) {
                return jugador;
            }
        }
        return null;
    }
}
