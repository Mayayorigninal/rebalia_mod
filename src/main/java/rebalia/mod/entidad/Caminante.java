package rebalia.mod.entidad;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import rebalia.mod.Ajustes;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Caminos;
import rebalia.mod.datos.Punto;
import rebalia.mod.datos.Ruta;
import rebalia.mod.poblacion.Poblacion;
import rebalia.mod.poblacion.Vecino;
import rebalia.mod.rutina.Plan;
import rebalia.mod.rutina.Planificador;
import rebalia.mod.rutina.QueHace;
import rebalia.mod.rutina.Tramo;

/**
 * Lleva el cuerpo de un NPC por su plan del día: o va de camino a un lugar, o está instalado en él.
 * De caminar se encarga {@link Marcha}; de sentarse, acostarse o trabajar, {@link Instalador}.
 */
public final class Caminante {
    private static final int PENSAR_CADA = 10;
    /** De lejos se mueve cada 3 ticks, que es cada cuánto Minecraft avisa a los jugadores. */
    private static final int PASO_LEJOS = 3;
    private static final float GIRO_AL_HABLAR = 15;

    private final NpcEntity npc;
    private final Vecino vecino;
    private final Instalador instalador;
    private final Marcha marcha;
    private Tramo tramo;
    /** Hacia dónde miraba antes de voltear a hablar, o NaN si no está hablando. */
    private float giroAntes = Float.NaN;

    Caminante(NpcEntity npc, Vecino vecino) {
        this.npc = npc;
        this.vecino = vecino;
        this.instalador = new Instalador(npc, vecino);
        this.marcha = new Marcha(npc, vecino);
    }

    /** Si anda fuera de su ruta, con la física normal de Minecraft. */
    boolean vaSuelto() {
        return marcha.vaSuelta();
    }

    public Tramo tramo() {
        return tramo;
    }

    public boolean vaCaminando() {
        return marcha.ruta() != null;
    }

    private ServerLevel nivel() {
        return (ServerLevel) npc.level();
    }

    private Caminos caminos() {
        return vecino.poblacion().datos().caminos();
    }

    /** Actualiza lo que se lee bajo su nombre. */
    void anunciar() {
        if (tramo != null) {
            npc.anunciar(tramo.paso().faena(), Ajustes.QUE_HACE.get() ? QueHace.de(vecino.ficha(), tramo, vaCaminando())
                    : vecino.ficha().titulo());
        }
    }

    /** Lo pone donde le toca según la hora. Se usa al aparecer y cuando el tiempo da un salto. */
    public void colocar() {
        instalador.levantar();
        long hora = Poblacion.hora(nivel());
        Plan plan = vecino.plan(hora, Poblacion.ritmo(nivel()));
        tramo = plan.tramo(hora);
        if (plan.yaLlego(tramo, hora)) {
            instalarse();
        } else {
            salir(tramo.ruta(), plan.avance(tramo, hora));
            marcha.colocar();
        }
    }

    /** Lo último antes de desaparecer: no deja camas ocupadas. */
    public void irse() {
        instalador.soltarMueble();
    }

    void tick() {
        ServerPlayer oyente = vecino.oyente();
        if (oyente != null && tramo != null && (!marcha.vaSuelta() || npc.onGround())) {
            atender(oyente);
            return;
        }
        if (!Float.isNaN(giroAntes)) {
            if (!vaCaminando() && estaDePie()) {
                npc.girar(giroAntes);
            }
            giroAntes = Float.NaN;
            npc.ponerAtencion(false);
        }
        if (marcha.vaSuelta()) {
            marcha.rodear();
            return;
        }
        int ticks = vecino.nivel() == Vecino.Nivel.LEJOS ? PASO_LEJOS : 1;
        int turno = npc.tickCount + npc.getId();
        if (turno % ticks != 0) {
            return;
        }
        if (tramo == null || turno % PENSAR_CADA < ticks) {
            pensar();
        }
        if (!vaCaminando()) {
            return;
        }
        if (ticks == 1 && turno % 4 == 0) {
            marcha.cederElPaso();
        }
        if (marcha.avanzar(ticks)) {
            instalarse();
        }
    }

    private boolean estaDePie() {
        return npc.getPose() == Pose.STANDING && !npc.estaSentado();
    }

    /** Se queda donde está y voltea a ver a quien le habla. Su plan sigue corriendo: después apura el paso. */
    private void atender(ServerPlayer oyente) {
        if (Float.isNaN(giroAntes)) {
            giroAntes = npc.getYRot();
            npc.ponerAtencion(true);
            if (vaCaminando()) {
                marcha.detenerse();
            }
        }
        if (estaDePie()) {
            double dx = oyente.getX() - npc.getX();
            double dz = oyente.getZ() - npc.getZ();
            float hacia = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90;
            npc.girar(Mth.approachDegrees(npc.getYRot(), hacia, GIRO_AL_HABLAR));
        }
    }

    private void pensar() {
        long hora = Poblacion.hora(nivel());
        Plan plan = vecino.plan(hora, Poblacion.ritmo(nivel()));
        Tramo toca = plan.tramo(hora);
        if (tramo == null) {
            colocar();
        } else if (toca != tramo) {
            cambiarDeTramo(toca);
        }
        if (npc.isRemoved()) {
            return;
        }
        if (vaCaminando()) {
            marcha.apurarseSiFaltanMasDe(tramo.ruta() == null ? 0 : tramo.ruta().largo() - plan.avance(tramo, hora));
        } else {
            instalador.revisar(tramo);
        }
    }

    private void cambiarDeTramo(Tramo toca) {
        Tramo anterior = tramo;
        tramo = toca;
        if (vaCaminando()) {
            if (!marcha.ruta().fin().equals(toca.destino())) {
                redirigir();
            }
        } else if (toca.destino().equals(instalador.lugar())) {
            if (anterior.actividad() != toca.actividad() || !Objects.equals(anterior.mano(), toca.mano())) {
                instalador.levantar();
                instalarse();
            }
            anunciar();
        } else {
            instalador.levantar();
            Punto desde = instalador.lugar();
            seguir(toca.ruta() != null && toca.ruta().inicio().equals(desde) ? toca.ruta()
                    : Planificador.rutaEntre(caminos(), desde, toca.destino()));
        }
    }

    /** Iba a un lugar y ahora le toca otro: sigue hasta la próxima esquina y de ahí toma la ruta nueva. */
    private void redirigir() {
        Punto esquina = marcha.proximaEsquina();
        Ruta resto = caminos().ruta(esquina.nombre(), tramo.destino().nombre());
        if (resto == null) {
            seguir(null);
            return;
        }
        List<Punto> puntos = new ArrayList<>(resto.puntos());
        puntos.set(0, esquina);
        puntos.set(puntos.size() - 1, tramo.destino());
        puntos.addFirst(new Punto("", npc.getX(), npc.getY(), npc.getZ()));
        seguir(new Ruta(puntos));
    }

    private void seguir(Ruta nueva) {
        if (nueva == null) {
            // No hay camino marcado, y el validador ya lo avisó: aparece allá.
            vecino.poblacion().recolocar(vecino);
        } else {
            salir(nueva, 0);
        }
    }

    private void salir(Ruta ruta, double desde) {
        instalador.salir();
        marcha.empezar(ruta, desde);
        npc.ponerActividad(Actividad.PASEAR, false);
        npc.tomar(tramo.mano());
        anunciar();
    }

    private void instalarse() {
        instalador.instalar(tramo);
        marcha.terminar();
        anunciar();
    }
}
