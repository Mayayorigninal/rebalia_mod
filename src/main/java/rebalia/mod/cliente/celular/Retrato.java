package rebalia.mod.cliente.celular;

import com.mojang.authlib.GameProfile;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.Pose;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * El personaje de otro jugador, de la cintura para arriba y con su aspecto, para la videollamada ligera. Es un muñeco
 * aparte: funciona aunque esté lejos o en otra dimensión.
 */
final class Retrato {
    private static final Map<UUID, RemotePlayer> MUNECOS = new HashMap<>();
    /** Lo que mide un bloque dentro del recuadro, según su lado más corto. */
    private static final float ACERCAR = 0.85f;

    private Retrato() {
    }

    /** Quien lo llama ya recortó el recuadro: el cuerpo sigue hacia abajo. */
    static void dibujar(GuiGraphics dibujo, UUID quien, String nombre, EstadoDeLlamada.PoseSuave pose, int x, int y, int ancho, int alto) {
        var mundo = Minecraft.getInstance().level;
        if (mundo == null) {
            return;
        }
        RemotePlayer muneco = MUNECOS.get(quien);
        if (muneco == null || muneco.level() != mundo) {
            muneco = new RemotePlayer(mundo, new GameProfile(quien, nombre));
            // Tan lejos no se dibuja el letrero con su nombre, que ya está abajo.
            muneco.setPos(0, 100_000, 0);
            MUNECOS.put(quien, muneco);
        }
        // Mira hacia quien ve la pantalla: 180 grados es de frente.
        float giro = 180 + (pose == null ? 0 : pose.giro);
        float inclina = pose == null ? 0 : pose.inclina;
        float golpe = pose == null ? 0 : pose.golpe;
        muneco.yBodyRot = muneco.yBodyRotO = 180;
        muneco.setYRot(180);
        muneco.yHeadRot = muneco.yHeadRotO = giro;
        muneco.setXRot(inclina);
        muneco.xRotO = inclina;
        muneco.attackAnim = muneco.oAttackAnim = golpe;
        muneco.setPose(pose != null && pose.agachado ? Pose.CROUCHING : Pose.STANDING);
        float tamano = Math.min(ancho, alto) * ACERCAR;
        float brinco = pose != null && pose.saltando ? tamano * 0.12f : 0;
        InventoryScreen.renderEntityInInventory(dibujo, x + ancho / 2f, y + alto * 0.55f - brinco, tamano,
                new Vector3f(0, 1.35f, 0), new Quaternionf().rotateZ((float) Math.PI), null, muneco);
    }

    static void olvidar() {
        MUNECOS.clear();
    }
}
