package rebalia.mod.cliente;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.core.Direction;

/**
 * El cuerpo de un jugador con codos y rodillas. Cada brazo y cada pierna son dos cajas de seis pixeles de alto en vez de
 * una de doce, y usan los mismos pixeles de la misma textura, así que cualquier piel o ropa sirve.
 */
final class CuerpoDoblado {
    /** La parte que se dobla, dentro de cada brazo o pierna. */
    static final String PUNTA = "punta";

    // En estas cajas «DOWN» es la cara de arriba, la del hombro, y «UP» la de abajo, la palma o la suela.
    private static final Set<Direction> MENOS_ABAJO = EnumSet.complementOf(EnumSet.of(Direction.UP));
    private static final Set<Direction> LADOS = EnumSet.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST);
    private static final Set<Direction> SOLO_ARRIBA = EnumSet.of(Direction.DOWN);
    private static final Set<Direction> SOLO_ABAJO = EnumSet.of(Direction.UP);

    /** Cuánto sobresale la ropa de encima. */
    private static final float ROPA = 0.25f;

    private CuerpoDoblado() {
    }

    static ModelPart crear(boolean brazosDelgados) {
        ModelPart entero = LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, brazosDelgados), 64, 64).bakeRoot();
        Map<String, ModelPart> partes = new HashMap<>();
        for (String igual : List.of("head", "hat", "body", "jacket", "ear", "cloak")) {
            partes.put(igual, entero.getChild(igual));
        }
        int ancho = brazosDelgados ? 3 : 4;
        float x = brazosDelgados ? -2 : -3;
        // Los dos números que siguen al nombre son su esquina en la textura.
        doblar(partes, entero, "right_arm", 40, 16, x, -2, ancho, 0);
        doblar(partes, entero, "right_sleeve", 40, 32, x, -2, ancho, ROPA);
        doblar(partes, entero, "left_arm", 32, 48, -1, -2, ancho, 0);
        doblar(partes, entero, "left_sleeve", 48, 48, -1, -2, ancho, ROPA);
        doblar(partes, entero, "right_leg", 0, 16, -2, 0, 4, 0);
        doblar(partes, entero, "right_pants", 0, 32, -2, 0, 4, ROPA);
        doblar(partes, entero, "left_leg", 16, 48, -2, 0, 4, 0);
        doblar(partes, entero, "left_pants", 0, 48, -2, 0, 4, ROPA);
        return new ModelPart(List.of(), partes);
    }

    private static void doblar(Map<String, ModelPart> partes, ModelPart entero, String nombre, int u, int v, float x, float y,
                               int ancho, float extra) {
        ModelPart punta = new ModelPart(List.of(
                caja(u, v + 6, x, 0, ancho, extra, LADOS),
                caja(u, v + 6, x, 0, ancho, extra, SOLO_ARRIBA),
                caja(u, v, x, 0, ancho, extra, SOLO_ABAJO)), Map.of());
        colocar(punta, PartPose.offset(0, y + 6, 0));
        ModelPart base = new ModelPart(List.of(caja(u, v, x, y, ancho, extra, MENOS_ABAJO)), Map.of(PUNTA, punta));
        colocar(base, entero.getChild(nombre).getInitialPose());
        partes.put(nombre, base);
    }

    private static ModelPart.Cube caja(int u, int v, float x, float y, int ancho, float extra, Set<Direction> caras) {
        // A lo alto no sobresale: si no, las dos mitades se encimarían y la tela parpadearía.
        return new ModelPart.Cube(u, v, x, y, -2, ancho, 6, 4, extra, 0, extra, false, 64, 64, caras);
    }

    private static void colocar(ModelPart parte, PartPose postura) {
        parte.setInitialPose(postura);
        parte.loadPose(postura);
    }
}
