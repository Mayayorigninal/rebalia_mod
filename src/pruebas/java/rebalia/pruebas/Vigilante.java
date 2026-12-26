package rebalia.pruebas;

import com.mojang.logging.LogUtils;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import rebalia.mod.datos.Hora;
import rebalia.mod.datos.Posicion;
import rebalia.mod.poblacion.Poblacion;
import rebalia.mod.poblacion.Vecino;

/** Sigue a todos los NPCs tick por tick y anota lo que un jugador notaría: saltos, retrasos y gente atorada. */
final class Vigilante {
    private static final Logger REGISTRO = LogUtils.getLogger();
    /** Sentarse o levantarse de la cama mueve hasta tres bloques; caminando, ni uno. */
    private static final double SALTO = 1.2;
    private static final double ACOMODO = 3;
    private static final double RETRASO = 8;
    private static final int PARADO = 80;

    /** @param quieto ticks que lleva sin moverse aunque va de camino */
    private record Visto(Vec3 lugar, boolean caminaba, int quieto) {
    }

    private final Map<String, Visto> anteriores = new HashMap<>();
    private final Map<String, Integer> cuentas = new TreeMap<>();
    private double peorRetraso;
    private double sumaRetrasos;
    private long muestras;
    private int avisos;

    void revisar(Poblacion poblacion) {
        for (Vecino vecino : poblacion.vecinos()) {
            var cuerpo = vecino.cuerpo();
            String id = vecino.ficha().id();
            if (cuerpo == null) {
                anteriores.remove(id);
                continue;
            }
            Vec3 ahora = cuerpo.position();
            boolean camina = cuerpo.caminante().vaCaminando();
            Visto antes = anteriores.get(id);
            int quieto = camina && antes != null && antes.lugar().equals(ahora) ? antes.quieto() + 1 : 0;
            anteriores.put(id, new Visto(ahora, camina, quieto));
            long hora = Poblacion.hora(cuerpo.level());
            if (antes != null) {
                boolean seguido = camina && antes.caminaba();
                if (antes.lugar().distanceTo(ahora) > (seguido ? SALTO : ACOMODO)) {
                    anotar(seguido ? "salto caminando" : "salto al acomodarse", vecino, hora, antes.lugar(), ahora);
                }
            }
            if (quieto == PARADO) {
                anotar("parado en el camino", vecino, hora, ahora, ahora);
            }
            Posicion toca = vecino.dondeLeToca(hora, Poblacion.ritmo(cuerpo.level()));
            double retraso = Math.hypot(toca.x - ahora.x, toca.z - ahora.z);
            peorRetraso = Math.max(peorRetraso, retraso);
            sumaRetrasos += retraso;
            muestras++;
            if (retraso > RETRASO && cuerpo.tickCount % 100 == 0) {
                anotar("lejos de su plan", vecino, hora, new Vec3(toca.x, toca.y, toca.z), ahora);
            }
            if (Math.abs(toca.y - ahora.y) > 1.1) {
                anotar("altura rara", vecino, hora, new Vec3(toca.x, toca.y, toca.z), ahora);
            }
        }
    }

    private void anotar(String que, Vecino vecino, long hora, Vec3 uno, Vec3 otro) {
        cuentas.merge(que, 1, Integer::sum);
        if (avisos++ < 60) {
            var tramo = vecino.cuerpo().caminante().tramo();
            var punto = vecino.poblacion().datos().caminos().cercano(vecino.ficha().mundo(), otro.x, otro.y, otro.z, 20);
            Vec3 desde = punto == null ? Vec3.ZERO : new Vec3(punto.x(), punto.y(), punto.z());
            REGISTRO.info("VIGILANTE {}: {} a las {} ({}), de {} a {}, junto a {}, iba a {} en {}", que, vecino.ficha().id(),
                    Hora.deTicks(hora), vecino.nivel(), corto(uno.subtract(desde)), corto(otro.subtract(desde)),
                    punto == null ? "nada" : punto.nombre(), tramo.actividad().nombre(), tramo.destino().nombre());
        }
    }

    private static String corto(Vec3 lugar) {
        return "%+.1f %+.1f %+.1f".formatted(lugar.x, lugar.y, lugar.z);
    }

    boolean todoBien() {
        return cuentas.isEmpty();
    }

    String resumen() {
        return "retraso medio %.2f, peor %.1f, %s".formatted(sumaRetrasos / Math.max(1, muestras), peorRetraso, cuentas);
    }
}
