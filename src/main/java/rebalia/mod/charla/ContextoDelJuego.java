package rebalia.mod.charla;

import com.mojang.logging.LogUtils;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import rebalia.mod.Registros;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Dia;
import rebalia.mod.datos.Punto;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Instante;
import rebalia.mod.dialogo.Memoria;
import rebalia.mod.dialogo.Pedido;
import rebalia.mod.poblacion.Poblacion;
import rebalia.mod.poblacion.Vecino;

/** Lo que un diálogo ve y hace en el mundo de verdad. */
final class ContextoDelJuego implements Contexto {
    private static final Logger REGISTRO = LogUtils.getLogger();

    private final ServerPlayer jugador;
    private final Vecino vecino;
    private final String dialogo;

    ContextoDelJuego(ServerPlayer jugador, Vecino vecino) {
        this.jugador = jugador;
        this.vecino = vecino;
        this.dialogo = vecino.ficha().dialogo() == null ? "" : vecino.ficha().dialogo().id();
    }

    @Override
    public String jugador() {
        return jugador.getGameProfile().getName();
    }

    @Override
    public String jugadorEnComandos() {
        // Sin cuentas verificadas, alguien podría llamarse «@a».
        return jugador().matches("\\w+") ? jugador() : jugador.getStringUUID();
    }

    @Override
    public String npc() {
        return vecino.ficha().id();
    }

    @Override
    public String nombreDelNpc() {
        return vecino.ficha().nombre();
    }

    @Override
    public Memoria memoria() {
        return jugador.getData(Registros.MEMORIA);
    }

    @Override
    public Memoria memoriaDeTodos() {
        return MemoriaGuardada.deTodos(jugador.server);
    }

    @Override
    public Instante ahora() {
        return MemoriaGuardada.ahora(jugador.server);
    }

    @Override
    public int azar(int cuantos) {
        return jugador.getRandom().nextInt(cuantos);
    }

    @Override
    public int cuantos(String objeto) {
        return Objetos.cuantos(jugador, objeto);
    }

    @Override
    public Pedido leFalta(List<Pedido> pedidos) {
        return Objetos.leFalta(jugador, pedidos);
    }

    @Override
    public String clima() {
        ServerLevel nivel = jugador.serverLevel();
        return nivel.isThundering() ? "tormenta" : nivel.isRaining() ? "lluvia" : "despejado";
    }

    @Override
    public boolean esDia(String cual) {
        Dia dia = vecino.poblacion().datos().dias().get(cual);
        return dia != null && dia.toca(Dia.numero(Poblacion.hora(jugador.level())), npc());
    }

    @Override
    public boolean estaCerca(String nombre, double bloques) {
        Punto punto = vecino.poblacion().datos().caminos().punto(nombre);
        return punto != null && jugador.level().dimension().location().toString().equals(punto.mundo())
                && jugador.distanceToSqr(punto.x(), punto.y(), punto.z()) <= bloques * bloques;
    }

    @Override
    public Actividad haciendo() {
        if (vecino.cuerpo() != null) {
            return vecino.cuerpo().actividad();
        }
        ServerLevel nivel = vecino.poblacion().nivel(vecino);
        long hora = Poblacion.hora(nivel);
        var plan = vecino.plan(hora, Poblacion.ritmo(nivel));
        return plan.yaLlego(plan.tramo(hora), hora) ? plan.tramo(hora).actividad() : Actividad.PASEAR;
    }

    @Override
    public int nivel() {
        return jugador.experienceLevel;
    }

    @Override
    public String equipo() {
        return jugador.getTeam() == null ? null : jugador.getTeam().getName();
    }

    @Override
    public boolean tieneEtiqueta(String etiqueta) {
        return jugador.getTags().contains(etiqueta);
    }

    @Override
    public int puntos(String marcador) {
        var objetivo = jugador.getScoreboard().getObjective(marcador);
        var puntos = objetivo == null ? null : jugador.getScoreboard().getPlayerScoreInfo(jugador, objetivo);
        return puntos == null ? 0 : puntos.value();
    }

    @Override
    public boolean tieneLogro(String nombre) {
        ResourceLocation id = ResourceLocation.tryParse(nombre);
        var logro = id == null ? null : jugador.server.getAdvancements().get(id);
        return logro != null && jugador.getAdvancements().getOrStartProgress(logro).isDone();
    }

    @Override
    public void dar(String objeto, int cantidad) {
        if (Objetos.dar(jugador, objeto, cantidad)) {
            REGISTRO.info("{} dio {} × {} a {} (diálogo «{}»)", npc(), cantidad, objeto, jugador(), dialogo);
        } else {
            REGISTRO.warn("El diálogo «{}» quiso dar «{}», que no existe", dialogo, objeto);
        }
    }

    @Override
    public void quitar(String objeto, int cantidad) {
        Objetos.quitar(jugador, objeto, cantidad);
        REGISTRO.info("{} recibió {} × {} de {} (diálogo «{}»)", npc(), cantidad, objeto, jugador(), dialogo);
    }

    @Override
    public void sonar(String nombre, double volumen, double tono) {
        ResourceLocation id = ResourceLocation.tryParse(nombre);
        if (id != null) {
            Vec3 lugar = vecino.cuerpo() == null ? jugador.position() : vecino.cuerpo().getEyePosition();
            var sonido = jugador.registryAccess().registryOrThrow(Registries.SOUND_EVENT).getOptional(id)
                    .orElseGet(() -> SoundEvent.createVariableRangeEvent(id));
            jugador.level().playSound(null, lugar.x, lugar.y, lugar.z, sonido, SoundSource.NEUTRAL, (float) volumen, (float) tono);
        }
    }

    @Override
    public void comando(String comando) {
        LimiteDeComandos.ejecutar(jugador, comando, dialogo);
    }
}
