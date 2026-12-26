package rebalia.mod.cliente;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Una animación escrita como las de Blockbench (formato de Minecraft Bedrock): para cada parte del cuerpo, sus giros en
 * grados en ciertos segundos. Solo se usan giros; entre un momento y otro se pasa con suavidad. También puede llevar lo que
 * suena («sound_effects») y las partículas que saltan («particle_effects») en ciertos segundos.
 */
final class Animacion {
    /** Las partes que se pueden mover, en el orden en que {@link ModeloNpc} las entrega. */
    static final List<String> PARTES = List.of("head", "rightArm", "leftArm", "rightLeg", "leftLeg",
            "rightElbow", "leftElbow", "rightKnee", "leftKnee");

    /** El tronco. Solo se dobla hacia adelante desde la cadera, y {@link ModeloNpc} acomoda lo demás. */
    private static final String CUERPO = "body";

    private record Pista(int parte, float[] tiempos, float[] giros) {
        /** Cuánto gira en ese eje, 0 a 2, en ese segundo. */
        private float en(float momento, int eje) {
            int i = 0;
            while (i < tiempos.length - 2 && tiempos[i + 1] <= momento) {
                i++;
            }
            int j = Math.min(i + 1, tiempos.length - 1);
            float entre = j == i ? 0 : Mth.clamp((momento - tiempos[i]) / (tiempos[j] - tiempos[i]), 0, 1);
            return Mth.lerp(entre * entre * (3 - 2 * entre), giros[i * 3 + eje], giros[j * 3 + eje]);
        }
    }

    /**
     * @param que      un sonido o una partícula, como «minecraft:block.anvil.use»
     * @param suena    si es un sonido
     * @param fuerza   el volumen, o qué tan rápido salta
     * @param adelante a cuántos bloques de su cuerpo salta
     * @param cuantas  partículas de una vez
     * @param altura   y a qué altura
     */
    record Suceso(float segundo, String que, boolean suena, float fuerza, float adelante, float altura, int cuantas) {
    }

    private final List<Pista> pistas = new ArrayList<>();
    private final List<Suceso> sucesos = new ArrayList<>();
    private final float largo;
    private Pista cuerpo;

    private Animacion(float largo) {
        this.largo = largo;
    }

    static Animacion leer(JsonObject escrita) {
        var animacion = new Animacion(escrita.get("animation_length").getAsFloat());
        for (var hueso : escrita.getAsJsonObject("bones").entrySet()) {
            int parte = PARTES.indexOf(hueso.getKey());
            boolean esElCuerpo = hueso.getKey().equals(CUERPO);
            if (parte < 0 && !esElCuerpo) {
                throw new IllegalArgumentException("no hay una parte «" + hueso.getKey() + "». Puede ser: " + CUERPO + ", "
                        + String.join(", ", PARTES));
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
            Pista pista = new Pista(parte, tiempos, giros);
            if (esElCuerpo) {
                animacion.cuerpo = pista;
            } else {
                animacion.pistas.add(pista);
            }
        }
        animacion.leerSucesos(escrita, "sound_effects", true);
        animacion.leerSucesos(escrita, "particle_effects", false);
        return animacion;
    }

    private void leerSucesos(JsonObject escrita, String campo, boolean suena) {
        if (!escrita.has(campo)) {
            return;
        }
        for (var suceso : escrita.getAsJsonObject(campo).entrySet()) {
            JsonObject datos = suceso.getValue().getAsJsonObject();
            sucesos.add(new Suceso(Float.parseFloat(suceso.getKey()), datos.get("effect").getAsString(), suena,
                    numero(datos, "fuerza", suena ? 0.4f : 0.5f), numero(datos, "adelante", 0.6f), numero(datos, "altura", 1),
                    (int) numero(datos, "cuantas", 4)));
        }
    }

    private static float numero(JsonObject datos, String campo, float siFalta) {
        return datos.has(campo) ? datos.get(campo).getAsFloat() : siFalta;
    }

    /** Lo que pasa entre esos dos momentos. */
    void entre(float antes, float ahora, Consumer<Suceso> hacer) {
        float momento = ahora % largo;
        float previo = momento - (ahora - antes);
        for (Suceso suceso : sucesos) {
            if (suceso.segundo > previo && suceso.segundo <= momento || suceso.segundo - largo > previo) {
                hacer.accept(suceso);
            }
        }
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
            float x = pista.en(momento, 0);
            float y = pista.en(momento, 1) * (espejo ? -1 : 1);
            float z = pista.en(momento, 2) * (espejo ? -1 : 1);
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

    /** Cuánto se dobla hacia adelante desde la cadera en ese segundo. */
    float inclinacion(float segundos) {
        return cuerpo == null ? 0 : cuerpo.en(segundos % largo, 0);
    }

    /** Después de la cabeza van en parejas: derecha e izquierda. */
    private static int delOtroLado(int parte) {
        return parte == 0 ? 0 : parte % 2 == 1 ? parte + 1 : parte - 1;
    }
}
