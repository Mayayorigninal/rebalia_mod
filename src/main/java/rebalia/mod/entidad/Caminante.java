package rebalia.mod.entidad;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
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
    private static final double A_UN_LADO = 0.4;

    private final NpcEntity npc;
    private final Vecino vecino;
    private final Instalador instalador;
    private final Marcha marcha;
    private Tramo tramo;
    /** Lo que hace fuera de su rutina, o null si la está siguiendo. */
    private Suelto aparte;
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
        return aparte != null || marcha.vaSuelta();
    }

    public Tramo tramo() {
        return tramo;
    }

    public boolean vaCaminando() {
        return aparte != null || marcha.ruta() != null;
    }

    /** Si va hacia el lugar que le toca, y no está ya en él. */
    public boolean vaDeCamino() {
        return marcha.ruta() != null;
    }

    /** Lo que hace fuera de su rutina, o null. */
    public Suelto aparte() {
        return aparte;
    }

    /** Deja su rutina para hacer eso. Al terminar regresa a donde le toque. */
    public void apartar(Suelto nuevo) {
        if (tramo == null) {
            colocar();
        }
        if (aparte != null) {
            aparte.terminar();
        } else {
            dejarDeAtender();
            instalador.levantar();
            instalador.salir();
            marcha.terminar();
        }
        aparte = nuevo;
        npc.ponerActividad(Actividad.PASEAR, false);
        npc.vestirArmadura(true);
        npc.ponerAnimo(nuevo.animo());
        anunciar();
    }

    private void seguirAparte() {
        if (aparte instanceof Regreso && vecino.oyente() != null) {
            aparte.parar();
            npc.voltear(vecino.oyente().position(), GIRO_AL_HABLAR);
            return;
        }
        boolean sigue = aparte.tick();
        if (aparte == null || npc.isRemoved()) {
            return;
        }
        if (npc.animo() != aparte.animo()) {
            npc.ponerAnimo(aparte.animo());
            anunciar();
        }
        if (sigue) {
            return;
        }
        if (aparte instanceof Regreso regreso) {
            volverALaRutina(regreso.llegoA());
        } else {
            apartar(new Regreso(npc));
        }
    }

    private void volverALaRutina(Punto desde) {
        dejarLoAparte();
        if (desde == null) {
            vecino.poblacion().recolocar(vecino);
            return;
        }
        long hora = Poblacion.hora(nivel());
        tramo = vecino.plan(hora, Poblacion.ritmo(nivel())).tramo(hora);
        if (desde.equals(tramo.destino())) {
            instalarse();
        } else {
            seguir(Planificador.rutaEntre(caminos(), desde, tramo.destino()));
        }
    }

    private void dejarLoAparte() {
        if (aparte != null) {
            aparte.terminar();
            aparte = null;
            npc.setTarget(null);
            npc.setDeltaMovement(Vec3.ZERO);
            npc.ponerAnimo(Animo.TRANQUILO);
        }
    }

    private ServerLevel nivel() {
        return (ServerLevel) npc.level();
    }

    private Caminos caminos() {
        return vecino.poblacion().datos().caminos();
    }

    /** Hacia dónde camina en cada tick, o cero si está quieto. */
    Vec3 paso() {
        return aparte != null || marcha.vaSuelta() ? npc.getDeltaMovement().multiply(1, 0, 1)
                : !Float.isNaN(giroAntes) || !vaCaminando() ? Vec3.ZERO : marcha.paso();
    }

    /** El lugar en el que está parado, o null si va de camino. */
    Vec3 parado() {
        return aparte == null && !vaCaminando() ? instalador.sitio() : !Float.isNaN(giroAntes) ? npc.position() : null;
    }

    /** Actualiza lo que se lee bajo su nombre. */
    void anunciar() {
        if (tramo != null && npc.animo() != Animo.TRANQUILO) {
            npc.anunciar(tramo.paso().faena(), QueHace.juntar(vecino.ficha(), Ajustes.QUE_HACE.get() ? npc.animo().haciendo : ""));
        } else if (tramo != null) {
            npc.anunciar(tramo.paso().faena(), Ajustes.QUE_HACE.get() ? QueHace.de(vecino.ficha(), tramo, vaCaminando())
                    : vecino.ficha().titulo());
        }
    }

    /** Lo pone donde le toca según la hora. Se usa al aparecer y cuando el tiempo da un salto. */
    public void colocar() {
        dejarLoAparte();
        instalador.levantar();
        long hora = Poblacion.hora(nivel());
        Plan plan = vecino.plan(hora, Poblacion.ritmo(nivel()));
        tramo = plan.tramo(hora);
        if (plan.yaLlego(tramo, hora)) {
            instalarse();
            instalador.acomodarseYa();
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
        if (aparte != null) {
            seguirAparte();
            return;
        }
        ServerPlayer oyente = vecino.oyente();
        Vec3 atiende = oyente != null ? oyente.position() : vecino.loQueMira();
        if (atiende != null && tramo != null && (!marcha.vaSuelta() || npc.onGround())) {
            atender(atiende, oyente != null);
            return;
        }
        dejarDeAtender();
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
            instalador.acomodarse(ticks);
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

    private void dejarDeAtender() {
        if (!Float.isNaN(giroAntes)) {
            if (!vaCaminando() && estaDePie()) {
                npc.girar(giroAntes);
            }
            giroAntes = Float.NaN;
            npc.ponerAtencion(false);
        }
    }

    /** Cuántos bloques va detrás de su plan. */
    double atraso() {
        return marcha.atraso();
    }

    /** Se queda donde está y voltea hacia allá. Su plan sigue corriendo: después apura el paso. */
    private void atender(Vec3 hacia, boolean leHablan) {
        npc.ponerAtencion(leHablan);
        if (Float.isNaN(giroAntes)) {
            giroAntes = npc.getYRot();
            if (vaCaminando()) {
                marcha.detenerse();
            }
        }
        if (estaDePie()) {
            npc.voltear(hacia, GIRO_AL_HABLAR);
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
        seguir(desdeAqui(new Ruta(puntos, resto.anchos())));
    }

    /** La misma, pero empieza donde está parado. */
    private Ruta desdeAqui(Ruta ruta) {
        List<Punto> puntos = new ArrayList<>(ruta.puntos());
        puntos.addFirst(new Punto("", npc.getX(), npc.getY(), npc.getZ()));
        List<Double> anchos = new ArrayList<>(ruta.anchos());
        anchos.addFirst(0.0);
        return new Ruta(puntos, anchos);
    }

    private void seguir(Ruta nueva) {
        if (nueva == null) {
            // No hay camino marcado, y el validador ya lo avisó: aparece allá.
            vecino.poblacion().recolocar(vecino);
        } else {
            // Si se paró a un lado porque ya había alguien, primero vuelve a la calle: derecho podría toparse con un mueble.
            Punto inicio = nueva.inicio();
            salir(Math.hypot(npc.getX() - inicio.x(), npc.getZ() - inicio.z()) > A_UN_LADO ? desdeAqui(nueva) : nueva, 0);
        }
    }

    private void salir(Ruta ruta, double desde) {
        instalador.salir();
        marcha.empezar(ruta, desde);
        npc.ponerActividad(Actividad.PASEAR, false);
        npc.tomar(tramo.mano());
        npc.vestirArmadura(true);
        anunciar();
    }

    private void instalarse() {
        instalador.instalar(tramo);
        marcha.terminar();
        anunciar();
    }
}
