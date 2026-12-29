package rebalia.pruebas;

import com.mojang.logging.LogUtils;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import rebalia.mod.datos.Hora;
import rebalia.mod.datos.Posicion;
import rebalia.mod.datos.Punto;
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
    private static final int REVISAR_PUERTAS = 1200;

    /** @param quieto ticks que lleva sin moverse aunque va de camino */
    private record Visto(Vec3 lugar, boolean caminaba, int quieto) {
    }

    private final Map<String, Visto> anteriores = new HashMap<>();
    private final Map<String, Integer> cuentas = new TreeMap<>();
    private double peorRetraso;
    private double sumaRetrasos;
    private long muestras;
    private int avisos;
    private int ticks;
    private final Map<String, Integer> encimados = new TreeMap<>();

    void revisar(Poblacion poblacion) {
        if (++ticks % REVISAR_PUERTAS == 0) {
            revisarPuertas(poblacion);
        }
        contarEncimados(poblacion);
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

    /** Parejas que están una dentro de la otra, por tick. Sentados o dormidos no cuentan: cada quien tiene su mueble. */
    private void contarEncimados(Poblacion poblacion) {
        var cuerpos = poblacion.vecinos().stream().map(Vecino::cuerpo).filter(uno -> uno != null && !uno.estaSentado()
                && uno.actividad() != rebalia.mod.datos.Actividad.DORMIR).toList();
        encimados.merge("de pie", cuerpos.size(), Integer::sum);
        for (int i = 0; i < cuerpos.size(); i++) {
            for (int j = i + 1; j < cuerpos.size(); j++) {
                var uno = cuerpos.get(i);
                var otro = cuerpos.get(j);
                if (Math.hypot(uno.getX() - otro.getX(), uno.getZ() - otro.getZ()) < 0.45 && Math.abs(uno.getY() - otro.getY()) < 1) {
                    int andan = (uno.caminante().vaCaminando() ? 1 : 0) + (otro.caminante().vaCaminando() ? 1 : 0);
                    encimados.merge(andan == 0 ? "los dos quietos" : andan == 1 ? "uno pasa" : "los dos caminan", 1, Integer::sum);
                }
            }
        }
    }

    /** Quien cruza una puerta la cierra: no debe quedar ninguna abierta sin nadie junto a ella. */
    private void revisarPuertas(Poblacion poblacion) {
        poblacion.vecinos().stream().filter(vecino -> vecino.cuerpo() != null).findFirst().ifPresent(alguien -> {
            var nivel = alguien.cuerpo().level();
            for (Punto punto : poblacion.datos().caminos().puntos()) {
                BlockPos lugar = BlockPos.containing(punto.x(), punto.y() + 0.1, punto.z());
                BlockState bloque = nivel.getBlockState(lugar);
                if (bloque.getBlock() instanceof DoorBlock && bloque.getValue(DoorBlock.OPEN)
                        && nivel.getEntitiesOfClass(LivingEntity.class, new AABB(lugar).inflate(3)).isEmpty()) {
                    cuentas.merge("puerta abierta", 1, Integer::sum);
                    REGISTRO.info("VIGILANTE puerta abierta: {}", punto.nombre());
                }
            }
        });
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
        return "retraso medio %.2f, peor %.1f, %s, encimados %s".formatted(sumaRetrasos / Math.max(1, muestras), peorRetraso, cuentas, encimados);
    }
}
