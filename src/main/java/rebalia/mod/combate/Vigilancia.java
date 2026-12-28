package rebalia.mod.combate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Combate;
import rebalia.mod.datos.Posicion;
import rebalia.mod.dialogo.Suceso;
import rebalia.mod.entidad.Animo;
import rebalia.mod.entidad.NpcEntity;
import rebalia.mod.entidad.Suelto;
import rebalia.mod.poblacion.Consumo;
import rebalia.mod.poblacion.Poblacion;
import rebalia.mod.poblacion.Vecino;

/**
 * Decide quién pelea, quién huye y quién solo mira. Una vez por segundo junta los peligros del mundo en una sola lista
 * que sirve para todos: cien vecinos buscando cada quien por su lado sería lo caro.
 */
public final class Vigilancia {
    private static final int CADA = 20;
    /** A cuántos bloques de un monstruo se echa a correr quien no pelea. */
    private static final double HUYE_A = 9;
    /** A cuántos bloques ve un monstruo a un NPC. */
    private static final double LO_VEN_A = 16;
    /** Desde dónde se nota un golpe o una muerte. */
    private static final double TESTIGO = 16;
    /** Cuánto se alejan de su puesto persiguiendo, más de lo que cuidan. */
    private static final double DE_MAS = 8;
    private static final double ALTO = 8;
    private static final int MINUTO = 20 * 60;
    private static final int EN_PAZ = 20 * 30;

    /** Los golpes de un jugador en el último minuto. */
    private static final class Agravio {
        int golpes;
        long desde;
        /** Hasta cuándo lo persiguen, en ticks. */
        long hasta;
    }

    private record EnPaz(UUID quien, long hasta) {
    }

    private record Visto(Mob criatura, boolean peligro) {
    }

    private final Poblacion poblacion;
    private final Map<ServerLevel, List<Visto>> vistos = new HashMap<>();
    private final Map<UUID, Agravio> agravios = new HashMap<>();
    private final Map<Vecino, EnPaz> enPaz = new WeakHashMap<>();
    private long ahora;

    public Vigilancia(Poblacion poblacion) {
        this.poblacion = poblacion;
    }

    public void tick() {
        // Entre los dos turnos de Poblacion y de Ambiente, para no juntar el trabajo en el mismo tick.
        if (++ahora % CADA != 3) {
            return;
        }
        long antes = System.nanoTime();
        agravios.values().removeIf(uno -> uno.hasta < ahora && uno.desde + MINUTO < ahora);
        mirarAlrededor();
        for (Vecino vecino : poblacion.vecinos()) {
            if (estaAtento(vecino)) {
                vigilar(vecino);
            }
        }
        if (Ajustes.MONSTRUOS_ATACAN.get()) {
            vistos.values().forEach(lista -> lista.forEach(this::escogerVictima));
        }
        poblacion.consumo().sumar(Consumo.Parte.PELEAR, System.nanoTime() - antes);
    }

    private void mirarAlrededor() {
        vistos.clear();
        List<String> nombres = new ArrayList<>();
        for (Vecino vecino : poblacion.vecinos()) {
            if (vecino.cuerpo() != null) {
                vistos.computeIfAbsent((ServerLevel) vecino.cuerpo().level(), nivel -> new ArrayList<>());
                Combate combate = vecino.ficha().combate();
                if (combate != null) {
                    combate.ataca().stream().filter(cual -> Enemigos.esNombre(cual) && !nombres.contains(cual)).forEach(nombres::add);
                }
            }
        }
        vistos.forEach((nivel, lista) -> {
            for (Entity uno : nivel.getAllEntities()) {
                if (uno instanceof Mob criatura && criatura.isAlive() && !(criatura instanceof NpcEntity)) {
                    boolean peligro = Enemigos.esPeligro(criatura);
                    if (peligro || !nombres.isEmpty() && Enemigos.laNombran(nombres, criatura)) {
                        lista.add(new Visto(criatura, peligro));
                    }
                }
            }
        });
    }

    private static boolean estaAtento(Vecino vecino) {
        NpcEntity cuerpo = vecino.cuerpo();
        return cuerpo != null && cuerpo.isAlive() && cuerpo.actividad() != Actividad.DORMIR;
    }

    private void vigilar(Vecino vecino) {
        NpcEntity cuerpo = vecino.cuerpo();
        if (vecino.ficha().combate() != null) {
            LivingEntity enemigo = cuerpo.animo() == Animo.PELEA ? null : enemigoDe(vecino);
            if (enemigo != null) {
                pelear(vecino, enemigo, Suceso.MONSTRUO);
            }
            return;
        }
        if (cuerpo.animo() != Animo.TRANQUILO) {
            return;
        }
        Mob cerca = null;
        for (Visto uno : vistos.getOrDefault((ServerLevel) cuerpo.level(), List.of())) {
            if (uno.peligro && uno.criatura.isAlive() && cuerpo.distanceToSqr(uno.criatura) < HUYE_A * HUYE_A
                    && (cerca == null || cuerpo.distanceToSqr(uno.criatura) < cuerpo.distanceToSqr(cerca))
                    && cuerpo.hasLineOfSight(uno.criatura)) {
                cerca = uno.criatura;
            }
        }
        if (cerca != null) {
            huir(vecino, cerca, cerca.position(), Suceso.MONSTRUO);
        }
    }

    /** Un monstruo sin nadie a quien atacar escoge al NPC más cercano, si a ese NPC se le puede hacer algo. */
    private void escogerVictima(Visto uno) {
        Mob criatura = uno.criatura;
        if (!uno.peligro || !criatura.isAlive() || criatura.getTarget() != null || !Enemigos.seProvoca(criatura)) {
            return;
        }
        NpcEntity mejor = null;
        for (Vecino vecino : poblacion.vecinos()) {
            NpcEntity cuerpo = vecino.cuerpo();
            if (cuerpo == null || !cuerpo.isAlive() || cuerpo.level() != criatura.level()
                    || !vecino.ficha().vida().mortal() && vecino.ficha().combate() == null) {
                continue;
            }
            double distancia = criatura.distanceToSqr(cuerpo);
            if (distancia < LO_VEN_A * LO_VEN_A && (mejor == null || distancia < criatura.distanceToSqr(mejor))
                    && criatura.getSensing().hasLineOfSight(cuerpo)) {
                mejor = cuerpo;
            }
        }
        if (mejor != null) {
            criatura.setTarget(mejor);
        }
    }

    // ---- A quién atacar ----

    /** El enemigo más cercano que puede ver y que está en lo que cuida, o null. */
    LivingEntity enemigoDe(Vecino vecino) {
        NpcEntity cuerpo = vecino.cuerpo();
        Combate combate = vecino.ficha().combate();
        if (combate == null) {
            return null;
        }
        Vec3 puesto = puesto(vecino);
        LivingEntity mejor = null;
        for (Visto uno : vistos.getOrDefault((ServerLevel) cuerpo.level(), List.of())) {
            if (uno.criatura.isAlive() && Enemigos.loAtaca(combate, uno.criatura, uno.peligro)) {
                mejor = elMejor(vecino, puesto, mejor, uno.criatura);
            }
        }
        boolean aJugadores = combate.ataca().contains(Combate.JUGADORES);
        if (aJugadores || !agravios.isEmpty()) {
            for (ServerPlayer jugador : ((ServerLevel) cuerpo.level()).players()) {
                if (jugador.isAlive() && (esAgresor(jugador) || aJugadores && Enemigos.loAtaca(vecino, jugador))) {
                    mejor = elMejor(vecino, puesto, mejor, jugador);
                }
            }
        }
        return mejor;
    }

    private LivingEntity elMejor(Vecino vecino, Vec3 puesto, LivingEntity mejor, LivingEntity otro) {
        NpcEntity cuerpo = vecino.cuerpo();
        double cuida = vecino.ficha().combate().cuida();
        boolean sirve = otro.distanceToSqr(puesto) <= cuida * cuida && Math.abs(otro.getY() - puesto.y) <= ALTO
                && (mejor == null || cuerpo.distanceToSqr(otro) < cuerpo.distanceToSqr(mejor))
                && !loDejoEnPaz(vecino, otro) && cuerpo.hasLineOfSight(otro);
        return sirve ? otro : mejor;
    }

    /** Dónde le toca estar ahora. Quien patrulla lleva su puesto consigo. */
    private static Vec3 puesto(Vecino vecino) {
        NpcEntity cuerpo = vecino.cuerpo();
        Posicion p = vecino.dondeLeToca(Poblacion.hora(cuerpo.level()), Poblacion.ritmo(cuerpo.level()));
        return new Vec3(p.x, p.y, p.z);
    }

    /** Si conviene seguir peleando con él. */
    boolean valeLaPena(Vecino vecino, LivingEntity enemigo) {
        double hasta = vecino.ficha().combate().cuida() + DE_MAS;
        if (enemigo.distanceToSqr(puesto(vecino)) > hasta * hasta) {
            return false;
        }
        return !(enemigo instanceof ServerPlayer jugador) || jugador.canBeSeenAsEnemy()
                && (esAgresor(jugador) || Enemigos.loAtaca(vecino, jugador));
    }

    /** No pudo alcanzarlo: por un rato hace como que no lo ve. */
    void dejarEnPaz(Vecino vecino, LivingEntity enemigo) {
        enPaz.put(vecino, new EnPaz(enemigo.getUUID(), ahora + EN_PAZ));
    }

    private boolean loDejoEnPaz(Vecino vecino, LivingEntity otro) {
        EnPaz suyo = enPaz.get(vecino);
        return suyo != null && suyo.hasta > ahora && suyo.quien.equals(otro.getUUID());
    }

    private boolean esAgresor(ServerPlayer jugador) {
        Agravio agravio = agravios.get(jugador.getUUID());
        return agravio != null && agravio.hasta > ahora && Ajustes.DEFIENDEN_DE_JUGADORES.get() && jugador.canBeSeenAsEnemy();
    }

    private void culpar(ServerPlayer jugador, boolean deUnaVez) {
        Agravio agravio = agravios.computeIfAbsent(jugador.getUUID(), nuevo -> new Agravio());
        if (agravio.desde + MINUTO < ahora) {
            agravio.golpes = 0;
            agravio.desde = ahora;
        }
        if (++agravio.golpes > Ajustes.GOLPES_PERDONADOS.get() || deUnaVez) {
            agravio.hasta = ahora + MINUTO;
        }
    }

    /** Un diálogo lo volvió su enemigo. Quien no sabe pelear, huye. */
    public void provocar(Vecino vecino, ServerPlayer jugador) {
        if (estaAtento(vecino)) {
            agravios.computeIfAbsent(jugador.getUUID(), nuevo -> new Agravio()).hasta = ahora + MINUTO;
            defenderse(vecino, jugador, Suceso.ATACAR);
        }
    }

    /** Ya no lo persiguen: murió o se fue. */
    public void perdonar(ServerPlayer jugador) {
        agravios.remove(jugador.getUUID());
    }

    // ---- Lo que pasa cerca ----

    public void golpe(Vecino vecino, LivingEntity quien) {
        if (quien instanceof ServerPlayer jugador) {
            culpar(jugador, false);
        }
        enPaz.remove(vecino);
        poblacion.sentidos().paso(Enemigos.esPersona(quien) ? "golpe" : "ataque_de_monstruo", quien, vecino);
        if (sePerdona(quien)) {
            exclamar(vecino, Suceso.GOLPE);
            voltear(vecino, quien.position(), 40);
        } else {
            defenderse(vecino, quien, Suceso.GOLPE);
        }
        avisarAOtros(vecino, quien, Suceso.PELEA);
    }

    /** Se llama justo antes de que caiga. */
    public void murio(Vecino vecino, DamageSource origen) {
        NpcEntity cuerpo = vecino.cuerpo();
        poblacion.difuntos().anotar(vecino, cuerpo.getCombatTracker().getDeathMessage());
        poblacion.sentidos().murio(vecino, origen.getEntity());
        if (origen.getEntity() instanceof LivingEntity quien) {
            if (quien instanceof ServerPlayer jugador) {
                culpar(jugador, true);
            }
            avisarAOtros(vecino, quien, Suceso.MUERTE);
        }
    }

    private void avisarAOtros(Vecino victima, LivingEntity quien, Suceso suceso) {
        for (Vecino otro : poblacion.vecinos()) {
            if (otro == victima || !estaAtento(otro) || !estaCerca(otro, victima.cuerpo().level(), victima.cuerpo().position(), TESTIGO)
                    || otro.cuerpo().animo() == Animo.PELEA || !otro.cuerpo().hasLineOfSight(victima.cuerpo())) {
                continue;
            }
            if (sePerdona(quien) || quien instanceof NpcEntity) {
                exclamar(otro, suceso);
                voltear(otro, quien.position(), 40);
            } else {
                defenderse(otro, quien, suceso);
            }
        }
    }

    /** Un jugador que apenas le dio un golpe a alguien, o que está en creativo. */
    private boolean sePerdona(LivingEntity quien) {
        return quien instanceof ServerPlayer jugador && !esAgresor(jugador);
    }

    /** Una explosión en ese lugar. */
    public void explosion(ServerLevel nivel, Vec3 lugar) {
        ruido(nivel, lugar, 32, 16, Suceso.EXPLOSION);
    }

    /** @param fuerte si se oye lejos y asusta, como un arma de fuego, o si solo se nota de cerca, como un arco */
    public void disparo(ServerLevel nivel, Vec3 lugar, boolean fuerte) {
        ruido(nivel, lugar, fuerte ? 32 : 8, fuerte ? 16 : 0, Suceso.DISPARO);
    }

    private void ruido(ServerLevel nivel, Vec3 lugar, double seOye, double asusta, Suceso suceso) {
        for (Vecino vecino : poblacion.vecinos()) {
            if (!estaAtento(vecino) || vecino.cuerpo().animo() == Animo.PELEA || !estaCerca(vecino, nivel, lugar, seOye)) {
                continue;
            }
            if (estaCerca(vecino, nivel, lugar, asusta)) {
                poblacion.sentidos().susto(vecino, lugar);
            }
            if (vecino.ficha().combate() == null && estaCerca(vecino, nivel, lugar, asusta)) {
                huir(vecino, null, lugar, suceso);
            } else {
                exclamar(vecino, suceso);
                voltear(vecino, lugar, 60);
            }
        }
    }

    private static boolean estaCerca(Vecino vecino, Level nivel, Vec3 lugar, double bloques) {
        return vecino.cuerpo().level() == nivel && vecino.cuerpo().distanceToSqr(lugar) < bloques * bloques;
    }

    // ---- Qué hace cada quien ----

    private void defenderse(Vecino vecino, LivingEntity de, Suceso suceso) {
        if (vecino.ficha().combate() != null && valeLaPena(vecino, de)) {
            pelear(vecino, de, suceso);
        } else {
            huir(vecino, de, de.position(), suceso);
        }
    }

    private static void pelear(Vecino vecino, LivingEntity enemigo, Suceso suceso) {
        NpcEntity cuerpo = vecino.cuerpo();
        exclamar(vecino, suceso);
        Suelto haciendo = cuerpo.caminante().aparte();
        if (haciendo instanceof Pelea pelea) {
            // Con alguien ya enfrente no se distrae, salvo que el nuevo esté más cerca.
            if (pelea.enemigo() == null || cuerpo.distanceToSqr(enemigo) < cuerpo.distanceToSqr(pelea.enemigo())) {
                pelea.contra(enemigo);
            }
        } else {
            cuerpo.caminante().apartar(new Pelea(cuerpo, enemigo));
        }
    }

    private static void huir(Vecino vecino, Entity de, Vec3 lugar, Suceso suceso) {
        NpcEntity cuerpo = vecino.cuerpo();
        exclamar(vecino, suceso);
        if (!Ajustes.HUYEN.get() || vecino.ficha().combate() != null) {
            voltear(vecino, lugar, 40);
        } else if (cuerpo.caminante().aparte() instanceof Huida huida) {
            huida.huirDe(de, lugar);
        } else {
            cuerpo.caminante().apartar(new Huida(cuerpo, de, lugar));
        }
    }

    private static void voltear(Vecino vecino, Vec3 lugar, int ticks) {
        vecino.mirar(lugar, ticks);
    }

    private static void exclamar(Vecino vecino, Suceso suceso) {
        RebaliaMod.ambiente().exclamar(vecino, suceso);
    }
}
