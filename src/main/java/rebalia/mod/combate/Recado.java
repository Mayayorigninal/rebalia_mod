package rebalia.mod.combate;

import java.util.function.Supplier;
import net.minecraft.world.phys.Vec3;
import rebalia.mod.entidad.Animo;
import rebalia.mod.entidad.NpcEntity;
import rebalia.mod.entidad.Suelto;

/** Va corriendo a algún lado por algo urgente: a su casa, por un guardia, con un herido o a ver qué tronó. */
final class Recado extends Suelto {
    private static final int INTENTOS = 6;
    private static final int DURA = 20 * 25;

    private final Supplier<Vec3> adonde;
    private final double cerca;
    private final double paso;
    private final int seQueda;
    private final Animo animo;
    private final Runnable alLlegar;
    private int ticks;
    private int intentos;
    private int esperando = -1;

    /**
     * @param adonde   a dónde, que puede moverse; null si ya no hay a dónde ir
     * @param cerca    a cuántos bloques ya cuenta como que llegó
     * @param seQueda  ticks que se queda ahí
     * @param alLlegar lo que hace en cuanto llega
     */
    Recado(NpcEntity npc, Supplier<Vec3> adonde, double cerca, double paso, int seQueda, Animo animo, Runnable alLlegar) {
        super(npc);
        this.adonde = adonde;
        this.cerca = cerca;
        this.paso = paso;
        this.seQueda = seQueda;
        this.animo = animo;
        this.alLlegar = alLlegar;
    }

    @Override
    public Animo animo() {
        return esperando >= 0 && animo == Animo.HUYE ? Animo.SE_ESCONDE : animo;
    }

    @Override
    public boolean tick() {
        if (esperando >= 0) {
            return --esperando > 0;
        }
        Vec3 lugar = adonde.get();
        if (lugar == null || ++ticks > DURA) {
            return false;
        }
        abrirPuertas();
        if (npc.distanceToSqr(lugar) < cerca * cerca) {
            parar();
            npc.voltear(lugar, 180);
            esperando = seQueda;
            alLlegar.run();
            // Lo que hizo al llegar pudo darle otra cosa que hacer.
            return npc.caminante().aparte() != this || seQueda > 0;
        }
        if (vaEnCamino()) {
            return true;
        }
        if (++intentos > INTENTOS) {
            return false;
        }
        irA(lugar, paso);
        return true;
    }
}
