package rebalia.mod.cliente;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Una animación escrita como las de Blockbench (formato de Minecraft Bedrock): para cada parte del cuerpo, sus giros en
 * grados en ciertos segundos. Solo se usan giros; entre un momento y otro se pasa con suavidad.
 */
final class Animacion {
    /** Las partes que se pueden mover, en el orden en que {@link ModeloNpc} las entrega. */
    static final List<String> PARTES = List.of("head", "rightArm", "leftArm", "rightLeg", "leftLeg",
            "rightElbow", "leftElbow", "rightKnee", "leftKnee");

    private record Pista(int parte, float[] tiempos, float[] giros) {
    }

    private final List<Pista> pistas = new ArrayList<>();
    private final float largo;

    private Animacion(float largo) {
        this.largo = largo;
    }

    static Animacion leer(JsonObject escrita) {
        var animacion = new Animacion(escrita.get("animation_length").getAsFloat());
        for (var hueso : escrita.getAsJsonObject("bones").entrySet()) {
            int parte = PARTES.indexOf(hueso.getKey());
            if (parte < 0) {
                throw new IllegalArgumentException("no hay una parte «" + hueso.getKey() + "». Puede ser: " + String.join(", ", PARTES));
            }
            JsonObject cuadros = hueso.getValue().getAsJsonObject().getAsJsonObject("rotation");
            var tiempos = new float[cuadros.size()];
            var giros = new float[tiempos.length * 3];
            int i = 0;
            for (var cuadro : cuadros.entrySet()) {
                tiempos[i] = Float.parseFloat(cuadro.getKey());
                JsonArray tres = cuadro.getValue().getAsJsonArray();
                for (int eje = 0; eje < 3; eje++) {
                    giros[i * 3 + eje] = tres.get(eje).getAsFloat() * Mth.DEG_TO_RAD;
                }
                i++;
            }
            animacion.pistas.add(new Pista(parte, tiempos, giros));
        }
        return animacion;
    }

    /**
     * Mueve las partes que le tocan. La cabeza suma a donde mira; las demás van hacia el giro escrito.
     *
     * @param fuerza  de 0, sin efecto, a 1
     * @param espejo  si lo hace con el otro lado del cuerpo
     * @param partes  en el orden de {@link #PARTES}; pueden faltar las últimas, que son codos y rodillas
     */
    void aplicar(ModelPart[] partes, float segundos, float fuerza, boolean espejo) {
        float momento = segundos % largo;
        for (Pista pista : pistas) {
            int cual = espejo ? delOtroLado(pista.parte) : pista.parte;
            if (cual >= partes.length) {
                continue;
            }
            float[] tiempos = pista.tiempos;
            int i = 0;
            while (i < tiempos.length - 2 && tiempos[i + 1] <= momento) {
                i++;
            }
            int j = Math.min(i + 1, tiempos.length - 1);
            float entre = j == i ? 0 : Mth.clamp((momento - tiempos[i]) / (tiempos[j] - tiempos[i]), 0, 1);
            entre = entre * entre * (3 - 2 * entre);
            float x = Mth.lerp(entre, pista.giros[i * 3], pista.giros[j * 3]);
            float y = Mth.lerp(entre, pista.giros[i * 3 + 1], pista.giros[j * 3 + 1]) * (espejo ? -1 : 1);
            float z = Mth.lerp(entre, pista.giros[i * 3 + 2], pista.giros[j * 3 + 2]) * (espejo ? -1 : 1);
            ModelPart parte = partes[cual];
            if (cual == 0) {
                parte.xRot += x * fuerza;
                parte.yRot += y * fuerza;
                parte.zRot += z * fuerza;
            } else {
                parte.xRot = Mth.lerp(fuerza, parte.xRot, x);
                parte.yRot = Mth.lerp(fuerza, parte.yRot, y);
                parte.zRot = Mth.lerp(fuerza, parte.zRot, z);
            }
        }
    }

    /** Después de la cabeza van en parejas: derecha e izquierda. */
    private static int delOtroLado(int parte) {
        return parte == 0 ? 0 : parte % 2 == 1 ? parte + 1 : parte - 1;
    }
}
