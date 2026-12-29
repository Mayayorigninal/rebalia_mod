package rebalia.mod.charla;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;
import rebalia.mod.Registros;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Dia;
import rebalia.mod.datos.Faena;
import rebalia.mod.datos.Ficha;
import rebalia.mod.datos.Punto;
import rebalia.mod.dialogo.Contexto;
import rebalia.mod.dialogo.Correcciones;
import rebalia.mod.dialogo.Hablando;
import rebalia.mod.dialogo.Instante;
import rebalia.mod.dialogo.Memoria;
import rebalia.mod.dialogo.Misiones;
import rebalia.mod.dialogo.Parte;
import rebalia.mod.dialogo.Pedido;
import rebalia.mod.dinero.LectorDeTienda;
import rebalia.mod.entidad.NpcEntity;
import rebalia.mod.mente.Interior;
import rebalia.mod.mercado.Caja;
import rebalia.mod.mercado.Dinero;
import rebalia.mod.mercado.Tratos;
import rebalia.mod.poblacion.Poblacion;
import rebalia.mod.poblacion.Vecino;

/** Lo que un diálogo ve y hace en el mundo de verdad. */
public final class ContextoDelJuego implements Contexto {
    private static final Logger REGISTRO = LogUtils.getLogger();

    /** A cuántos bloques todavía se nota que alguien está mirando. */
    private static final double LEJOS_PARA_MIRAR = 8;

    private final ServerPlayer jugador;
    /** El id del NPC, o "" si no hay ninguno. */
    private final String npc;
    /** Null si ya no existe, que solo pasa con quien mandó una carta. */
    private final Vecino vecino;
    /** De dónde sale lo que pasa, para el registro. */
    private final String origen;
    private final List<Parte> ocurrido = new ArrayList<>();
    private String porAbrir;
    private Hablando hablando;
    /** Con qué otro vecino habla, si no es con el jugador. */
    private Interior conVecino;

    public ContextoDelJuego(ServerPlayer jugador, Vecino vecino) {
        this.jugador = jugador;
        this.npc = vecino.ficha().id();
        this.vecino = vecino;
        this.origen = "diálogo " + (vecino.ficha().dialogo() == null ? "" : vecino.ficha().dialogo().id());
    }

    /**
     * Para lo que le dice a otro vecino frente a ese jugador.
     *
     * @param otro   null si es al jugador
     * @param sabido lo que ya se sabe de esta plática, como el chisme que se cuentan
     */
    ContextoDelJuego(ServerPlayer jugador, Vecino vecino, Vecino otro, Map<String, String> sabido) {
        this(jugador, vecino);
        conVecino = otro == null ? vecino.poblacion().mentes().interior(vecino, jugador) : vecino.poblacion().mentes().interior(vecino, otro);
        hablando = new Hablando(conVecino, datos().reglas().piezas(), this, sabido);
    }

    /** Para lo que pasa lejos del NPC, como leer su carta. */
    ContextoDelJuego(ServerPlayer jugador, String npc, String origen) {
        this.jugador = jugador;
        this.npc = npc;
        this.vecino = RebaliaMod.poblacion().vecino(npc);
        this.origen = origen;
    }

    private static Datos datos() {
        return RebaliaMod.poblacion().datos();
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
        return npc;
    }

    @Override
    public String nombreDelNpc() {
        return Cartero.nombre(npc);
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
    public Interior interior() {
        return conVecino != null ? conVecino : vecino == null ? null : vecino.poblacion().mentes().interior(vecino, jugador);
    }

    @Override
    public Hablando hablando() {
        if (hablando == null) {
            Interior suyo = interior();
            hablando = suyo == null ? null : new Hablando(suyo, datos().reglas().piezas(), this);
        }
        return hablando;
    }

    @Override
    public boolean platica() {
        return vecino != null && vecino.ficha().alma().platicar();
    }

    @Override
    public Faena faena() {
        return vecino == null ? null : vecino.ficha().pasos().stream().filter(paso -> paso.actividad() == Actividad.TRABAJAR).map(Ficha.Paso::faena).findFirst().orElse(null);
    }

    /** Vecinos despiertos y jugadores que estén a la vista. */
    @Override
    public int mirones() {
        if (vecino == null || vecino.cuerpo() == null) {
            return 0;
        }
        return jugador.level().getEntitiesOfClass(LivingEntity.class, vecino.cuerpo().getBoundingBox().inflate(LEJOS_PARA_MIRAR), una ->
                una != jugador && una != vecino.cuerpo() && (una instanceof Player || una instanceof NpcEntity npc && npc.actividad() != Actividad.DORMIR)
                        && una.hasLineOfSight(vecino.cuerpo())).size();
    }

    @Override
    public Correcciones correcciones() {
        return datos().reglas().correcciones();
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
    public boolean llevaEnLaMano(String objeto) {
        if (objeto.equals(Pedido.ALGO)) {
            return Objetos.seRegala(jugador.getMainHandItem());
        }
        return Objetos.es(jugador.getMainHandItem(), objeto, jugador.registryAccess())
                || Objetos.es(jugador.getOffhandItem(), objeto, jugador.registryAccess());
    }

    @Override
    public void regalar() {
        ItemStack mano = jugador.getMainHandItem();
        if (!Objetos.seRegala(mano)) {
            return;
        }
        REGISTRO.info("{} recibió un regalo de {}: {}", npc(), jugador(), mano.getItemHolder().getRegisteredName());
        anotar("Le regalaste a " + nombreDelNpc(), mano.getItemHolder().getRegisteredName());
        String hecho = mano.is(Objetos.BUEN_REGALO) || mano.getRarity() != Rarity.COMMON ? "regalo" : "regalo_cualquiera";
        mano.shrink(1);
        if (interior() != null) {
            interior().sentir(hecho);
        }
    }

    @Override
    public Pedido leFalta(List<Pedido> pedidos) {
        return Objetos.leFalta(jugador, pedidos);
    }

    @Override
    public long monedas() {
        return Caja.tiene(jugador);
    }

    /** Lo que paga hablando cuenta junto con lo que paga en su tienda. */
    private Caja.Tope tope() {
        String suya = vecino == null ? null : vecino.ficha().tienda();
        var tienda = suya == null ? null : datos().tiendas().get(suya);
        return tienda != null ? Tratos.tope(tienda) : new Caja.Tope("npc/" + npc(), Ajustes.TOPE_POR_TIENDA.get());
    }

    @Override
    public long quedaPorPagarle() {
        return Caja.queda(jugador, tope());
    }

    @Override
    public String clima() {
        ServerLevel nivel = jugador.serverLevel();
        return nivel.isThundering() ? "tormenta" : nivel.isRaining() ? "lluvia" : "despejado";
    }

    @Override
    public boolean esDia(String cual) {
        Dia dia = datos().dias().get(cual);
        return dia != null && dia.toca(Dia.numero(Poblacion.hora(jugador.level())), npc());
    }

    @Override
    public boolean estaCerca(String nombre, double bloques) {
        Punto punto = datos().caminos().punto(nombre);
        return punto != null && jugador.level().dimension().location().toString().equals(punto.mundo())
                && jugador.distanceToSqr(punto.x(), punto.y(), punto.z()) <= bloques * bloques;
    }

    @Override
    public Actividad haciendo() {
        if (vecino == null) {
            return Actividad.PASEAR;
        }
        if (vecino.cuerpo() != null) {
            return vecino.cuerpo().actividad();
        }
        ServerLevel nivel = vecino.poblacion().nivel(vecino);
        long hora = Poblacion.hora(nivel);
        var plan = vecino.plan(hora, Poblacion.ritmo(nivel));
        return plan.yaLlego(plan.tramo(hora), hora) ? plan.tramo(hora).actividad() : Actividad.PASEAR;
    }

    @Override
    public boolean murio(String cual) {
        return RebaliaMod.poblacion().difuntos().tiene(cual);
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
            REGISTRO.info("{} dio {} × {} a {} ({})", npc(), cantidad, objeto, jugador(), origen);
            anotar(nombreDelNpc() + " te dio " + cantidad + " ×", objeto);
        } else {
            REGISTRO.warn("{} quiso dar «{}», que no existe", origen, objeto);
        }
    }

    @Override
    public void quitar(String objeto, int cantidad) {
        Objetos.quitar(jugador, objeto, cantidad);
        REGISTRO.info("{} recibió {} × {} de {} ({})", npc(), cantidad, objeto, jugador(), origen);
        anotar("Le entregaste a " + nombreDelNpc() + " " + cantidad + " ×", objeto);
    }

    @Override
    public void cobrar(long cantidad) {
        avisarSi(Caja.cobrar(jugador, cantidad, npc(), origen), "cobrarle", cantidad, "Le pagaste " + Dinero.texto(cantidad) + " a " + nombreDelNpc());
    }

    @Override
    public void pagar(long cantidad, boolean cuentaParaElTope) {
        avisarSi(Caja.pagar(jugador, cantidad, npc(), origen, cuentaParaElTope ? tope() : null), "pagarle", cantidad, nombreDelNpc() + " te pagó " + Dinero.texto(cantidad));
    }

    private void avisarSi(String motivo, String que, long cantidad, String hecho) {
        if (motivo != null) {
            REGISTRO.warn("{} no pudo {} {} a {} ({}): {}", npc(), que, cantidad, jugador(), origen, motivo);
        } else {
            anotar(hecho, "");
        }
    }

    /** @param objeto con el que termina, o "" */
    private void anotar(String que, String objeto) {
        ocurrido.add(Parte.evento(que, objeto));
    }

    @Override
    public void ocurrio(String que) {
        anotar(que, "");
    }

    /** Lo que ha pasado desde la última vez que se preguntó. */
    List<Parte> loOcurrido() {
        List<Parte> todo = List.copyOf(ocurrido);
        ocurrido.clear();
        return todo;
    }

    @Override
    public void abrir(String cual) {
        porAbrir = cual.equals(LectorDeTienda.LA_SUYA) ? vecino.ficha().tienda() : cual;
    }

    /** La tienda a la que lleva lo que se eligió, o null. */
    String porAbrir() {
        return porAbrir;
    }

    @Override
    public void sonar(String nombre, double volumen, double tono) {
        ResourceLocation id = ResourceLocation.tryParse(nombre);
        if (id != null) {
            Vec3 lugar = vecino == null || vecino.cuerpo() == null ? jugador.position() : vecino.cuerpo().getEyePosition();
            var sonido = jugador.registryAccess().registryOrThrow(Registries.SOUND_EVENT).getOptional(id)
                    .orElseGet(() -> SoundEvent.createVariableRangeEvent(id));
            jugador.level().playSound(null, lugar.x, lugar.y, lugar.z, sonido, SoundSource.NEUTRAL, (float) volumen, (float) tono);
        }
    }

    @Override
    public void comando(String comando) {
        LimiteDeComandos.ejecutar(jugador, comando, origen);
    }

    @Override
    public void atacar() {
        if (vecino != null) {
            RebaliaMod.vigilancia().provocar(vecino, jugador);
        }
    }

    @Override
    public void enviarCarta(String carta, int dias) {
        String motivo = Cartero.enviar(jugador, carta, npc, dias);
        if (motivo != null) {
            REGISTRO.info("{} no le mandó una carta a {} ({}): {}", npc(), jugador(), origen, motivo);
        }
    }

    @Override
    public void cambioDeMision(String mision, Misiones.Estado antes, Misiones.Estado ahora) {
        REGISTRO.info("La misión «{}» de {} pasó de {} a {} ({})", mision, jugador(), antes.nombre(), ahora.nombre(), origen);
        PuenteDeMisiones.avisar(jugador, mision, antes, ahora);
        if (antes != ahora && ahora != Misiones.Estado.SIN_EMPEZAR) {
            anotar((ahora == Misiones.Estado.ACTIVA ? "Empezaste" : "Terminaste") + " la misión «" + mision.replace('_', ' ') + "»", "");
        }
    }
}
