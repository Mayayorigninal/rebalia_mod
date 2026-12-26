package rebalia.mod.entidad;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Caminos;
import rebalia.mod.datos.Posicion;
import rebalia.mod.datos.Punto;
import rebalia.mod.datos.Ruta;
import rebalia.mod.poblacion.Poblacion;
import rebalia.mod.poblacion.Vecino;
import rebalia.mod.rutina.Plan;
import rebalia.mod.rutina.Planificador;
import rebalia.mod.rutina.Tramo;

/**
 * Lleva el cuerpo de un NPC por su plan del día. Avanza por la ruta marcada como un tren por su vía: solo
 * pregunta a qué altura está el suelo y si puede pasar por el siguiente bloque. Si algo tapa el camino,
 * se suelta de la vía, lo rodea y vuelve a ella.
 */
public final class Caminante {
    private static final int PENSAR_CADA = 10;
    /** De lejos se mueve cada 3 ticks, que es cada cuánto Minecraft avisa a los jugadores. */
    private static final int PASO_LEJOS = 3;
    /** A cuántos bloques ve venir una puerta o un obstáculo. */
    private static final double VISTA = 0.8;
    /** A cuántos bloques empieza a rodear a un jugador que le estorba, y cuánto espacio le deja. */
    private static final double VER_JUGADOR = 3;
    private static final double ESPACIO = 0.95;
    private static final int PACIENCIA = 60;
    /** Por la orilla del camino solo se pisa lo que está casi al mismo nivel: nadie se sube a una silla. */
    private static final double ESCALON = 0.6;
    private static final int TIEMPO_PARA_COLARSE = 300;
    private static final long NINGUNA = Long.MIN_VALUE;

    private final NpcEntity npc;
    private final Vecino vecino;
    private final Instalador instalador;
    private final Puertas puertas;
    private final Rodeo rodeo;
    private final Posicion aqui = new Posicion();
    private final Posicion delante = new Posicion();

    private Tramo tramo;
    /** Por dónde va, o null si está instalado en un lugar. */
    private Ruta ruta;
    private double avance;
    private double prisa = 1;

    /** Cuánto va a la derecha del centro del camino, cuánto quiere ir, y hasta dónde sigue fuera de su carril. */
    private double carril;
    private double carrilMeta;
    private double desviadoHasta;

    private int espera;
    private int esperado;
    private double sinEsperarHasta;

    private long celdaDelante = NINGUNA;
    private boolean tapado;
    private int tiempoTapado;

    Caminante(NpcEntity npc, Vecino vecino) {
        this.npc = npc;
        this.vecino = vecino;
        this.instalador = new Instalador(npc, vecino);
        this.puertas = new Puertas(npc);
        this.rodeo = new Rodeo(npc);
    }

    /** Si anda fuera de la vía, con la física normal de Minecraft. */
    boolean vaSuelto() {
        return rodeo.activo();
    }

    public Tramo tramo() {
        return tramo;
    }

    public boolean vaCaminando() {
        return ruta != null;
    }

    private ServerLevel nivel() {
        return (ServerLevel) npc.level();
    }

    private Caminos caminos() {
        return vecino.poblacion().datos().caminos();
    }

    /** Lo pone donde le toca según la hora. Se usa al aparecer y cuando el tiempo da un salto. */
    public void colocar() {
        instalador.levantar();
        long hora = Poblacion.hora(nivel());
        Plan plan = vecino.plan(hora, Poblacion.ritmo(nivel()));
        tramo = plan.tramo(hora);
        if (plan.yaLlego(tramo, hora)) {
            instalarse();
            return;
        }
        empezarRuta(tramo.ruta(), plan.avance(tramo, hora));
        carril = vecino.carril();
        ruta.en(avance, carril, aqui);
        if (!Terreno.cabe(nivel(), aqui.x, Terreno.sueloCercano(nivel(), aqui.x, aqui.y, aqui.z), aqui.z)) {
            carril = 0;
            ruta.en(avance, carril, aqui);
        }
        npc.poner(aqui.x, Terreno.sueloCercano(nivel(), aqui.x, aqui.y, aqui.z), aqui.z, aqui.giro);
    }

    /** Lo último antes de desaparecer: no deja puertas abiertas ni camas ocupadas. */
    public void irse() {
        instalador.soltarMueble();
        puertas.cerrar(nivel());
    }

    void tick() {
        if (rodeo.activo()) {
            double vuelta = rodeo.seguir();
            if (!Double.isNaN(vuelta)) {
                volverALaVia(vuelta);
            } else if (!rodeo.activo()) {
                celdaDelante = NINGUNA;
            }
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
        if (ruta == null) {
            return;
        }
        if (ticks == 1 && turno % 4 == 0) {
            cederElPaso();
        }
        if (espera > 0) {
            espera -= ticks;
        } else {
            avanzar(ticks);
        }
    }

    // ---- Qué le toca ----

    private void pensar() {
        long hora = Poblacion.hora(nivel());
        Plan plan = vecino.plan(hora, Poblacion.ritmo(nivel()));
        Tramo toca = plan.tramo(hora);
        if (tramo == null) {
            colocar();
        } else if (toca != tramo) {
            cambiarDeTramo(toca);
        }
        if (ruta != null) {
            // Quien se retrasó por ceder el paso o rodear algo aprieta un poco el paso.
            double debiaFaltar = tramo.ruta() == null ? 0 : tramo.ruta().largo() - plan.avance(tramo, hora);
            prisa = ruta.largo() - avance > Math.max(0, debiaFaltar) + 1.5 ? 1.25 : 1;
        }
    }

    private void cambiarDeTramo(Tramo toca) {
        Tramo anterior = tramo;
        tramo = toca;
        if (ruta != null) {
            if (!ruta.fin().equals(toca.destino())) {
                redirigir();
            }
        } else if (toca.destino().equals(instalador.lugar())) {
            if (anterior.actividad() != toca.actividad() || !Objects.equals(anterior.mano(), toca.mano())) {
                instalador.levantar();
                instalarse();
            }
        } else {
            instalador.levantar();
            Punto desde = instalador.lugar();
            seguir(toca.ruta() != null && toca.ruta().inicio().equals(desde) ? toca.ruta()
                    : Planificador.rutaEntre(caminos(), desde, toca.destino()));
        }
    }

    /** Iba a un lugar y ahora le toca otro: sigue hasta la próxima esquina y de ahí toma la ruta nueva. */
    private void redirigir() {
        int siguiente = Math.min(ruta.tramo(avance) + 1, ruta.puntos().size() - 1);
        while (ruta.puntos().get(siguiente).nombre().isEmpty()) {
            siguiente++;
        }
        Punto esquina = ruta.puntos().get(siguiente);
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
            empezarRuta(nueva, 0);
        }
    }

    private void instalarse() {
        olvidarObstaculo();
        ruta = null;
        instalador.instalar(tramo);
    }

    private void empezarRuta(Ruta nueva, double desde) {
        olvidarObstaculo();
        instalador.salir();
        ruta = Puertas.deFrente(nivel(), nueva);
        avance = desde;
        carrilMeta = vecino.carril();
        desviadoHasta = 0;
        sinEsperarHasta = 0;
        npc.ponerActividad(Actividad.PASEAR, false);
        npc.tomar(tramo.mano());
    }

    private void olvidarObstaculo() {
        espera = 0;
        esperado = 0;
        tapado = false;
        tiempoTapado = 0;
        celdaDelante = NINGUNA;
        rodeo.cancelar();
    }

    // ---- En la vía ----

    private void avanzar(int ticks) {
        double nuevo = avance + vecino.ficha().velocidad() * prisa * ticks;
        carril = Mth.approach((float) carril, (float) carrilMeta, 0.08f * ticks);
        mirarDelante(Math.min(nuevo + VISTA, ruta.largo()));
        if (tapado) {
            esperarHueco(ticks);
            return;
        }
        if (nuevo >= ruta.largo()) {
            instalarse();
            return;
        }
        ruta.en(nuevo, carril, aqui);
        if (saleDeLoCargado()) {
            vecino.poblacion().retirar(vecino);
            return;
        }
        noSaltar(vecino.ficha().velocidad() * prisa * ticks * 2);
        double suelo = Terreno.suelo(nivel(), aqui.x, aqui.z, npc.getY() + Terreno.SUBE, npc.getY() - Terreno.BAJA);
        avance = nuevo;
        npc.poner(aqui.x, Double.isNaN(suelo) ? npc.getY() : suelo, aqui.z,
                Mth.approachDegrees(npc.getYRot(), aqui.giro, 20 * ticks));
    }

    /** En las vueltas cerradas la vía cambia de lado de golpe; el cuerpo la alcanza en unos cuantos pasos. */
    private void noSaltar(double tope) {
        double dx = aqui.x - npc.getX();
        double dz = aqui.z - npc.getZ();
        double paso = Math.hypot(dx, dz);
        if (paso > tope) {
            aqui.x = npc.getX() + dx * tope / paso;
            aqui.z = npc.getZ() + dz * tope / paso;
        }
    }

    /** Moverse a un chunk sin cargar obligaría al servidor a cargarlo ahí mismo. */
    private boolean saleDeLoCargado() {
        return (Mth.floor(aqui.x) >> 4 != npc.chunkPosition().x || Mth.floor(aqui.z) >> 4 != npc.chunkPosition().z)
                && !nivel().isPositionEntityTicking(BlockPos.containing(aqui.x, npc.getY(), aqui.z));
    }

    /** Revisa el bloque al que va a llegar. Solo mira de nuevo cuando ese bloque cambia. */
    private void mirarDelante(double hasta) {
        if (avance > desviadoHasta) {
            carrilMeta = vecino.carril();
        }
        ruta.en(hasta, carrilMeta, delante);
        if (celda(delante) == celdaDelante) {
            return;
        }
        puertas.cerrarSiYaPaso(nivel());
        double desnivel = desnivel(delante, carrilMeta == 0 ? Terreno.JUSTO : Terreno.HOLGADO);
        if (carrilMeta != 0 && !(Math.abs(desnivel) < ESCALON)) {
            // Por la orilla no cabe, o tendría que treparse a algo: prueba por el centro del camino.
            ruta.en(hasta, 0, delante);
            double alCentro = desnivel(delante, Terreno.JUSTO);
            if (Double.isNaN(desnivel) || Math.abs(alCentro) < Math.abs(desnivel)) {
                desviarse(0, 4);
                desnivel = alCentro;
            } else {
                ruta.en(hasta, carrilMeta, delante);
            }
        }
        tapado = Double.isNaN(desnivel);
        celdaDelante = celda(delante);
        if (!tapado) {
            tiempoTapado = 0;
        }
    }

    private long celda(Posicion posicion) {
        return BlockPos.asLong(Mth.floor(posicion.x), Mth.floor(npc.getY() + 0.2), Mth.floor(posicion.z));
    }

    /** Cuánto sube o baja el suelo para llegar ahí, o NaN si no se puede pasar. Si hay una puerta, la abre. */
    private double desnivel(Posicion p, double medioAncho) {
        double suelo = Terreno.suelo(nivel(), p.x, p.z, npc.getY() + Terreno.SUBE, npc.getY() - Terreno.BAJA);
        if (Double.isNaN(suelo)) {
            return suelo;
        }
        puertas.abrir(nivel(), p.x, suelo, p.z);
        // Al bajar un escalón, el cuerpo todavía asoma sobre el de arriba.
        boolean cabe = Terreno.cabe(nivel(), p.x, Math.max(suelo, npc.getY()), p.z, medioAncho);
        return cabe ? suelo - npc.getY() : Double.NaN;
    }

    private void desviarse(double nuevoCarril, double cuantosBloques) {
        carrilMeta = nuevoCarril;
        desviadoHasta = avance + cuantosBloques;
    }

    /** Si un jugador le estorba, lo rodea. Si no hay por dónde, espera hasta 3 segundos y sigue de frente. */
    private void cederElPaso() {
        Player jugador = avance < sinEsperarHasta ? null : jugadorDelante();
        if (jugador == null) {
            return;
        }
        // Cuánto está el jugador a la derecha del centro del camino. Se pasa por el lado contrario.
        ruta.en(avance, 0, delante);
        double giro = delante.giro * Mth.DEG_TO_RAD;
        double lado = -(jugador.getX() - delante.x) * Math.cos(giro) - (jugador.getZ() - delante.z) * Math.sin(giro);
        double libre = lado > 0 ? lado - ESPACIO : lado + ESPACIO;
        ruta.en(Math.min(avance + 1.2, ruta.largo()), libre, delante);
        if (Math.abs(desnivel(delante, Terreno.JUSTO)) < ESCALON) {
            desviarse(libre, VER_JUGADOR);
        } else if (npc.distanceToSqr(jugador) < 2) {
            espera = 6;
            esperado += 4;
            if (esperado > PACIENCIA) {
                esperado = 0;
                espera = 0;
                sinEsperarHasta = avance + 3;
            }
        }
    }

    private Player jugadorDelante() {
        double frenteX = -Mth.sin(npc.getYRot() * Mth.DEG_TO_RAD);
        double frenteZ = Mth.cos(npc.getYRot() * Mth.DEG_TO_RAD);
        for (Player jugador : npc.level().players()) {
            double dx = jugador.getX() - npc.getX();
            double dz = jugador.getZ() - npc.getZ();
            double deFrente = dx * frenteX + dz * frenteZ;
            double deLado = Math.abs(dx * frenteZ - dz * frenteX);
            if (deFrente > 0 && deFrente < VER_JUGADOR && deLado < ESPACIO - 0.1 && !jugador.isSpectator()
                    && Math.abs(jugador.getY() - npc.getY()) < 1.5) {
                return jugador;
            }
        }
        return null;
    }

    // ---- Obstáculos ----

    private void esperarHueco(int ticks) {
        // De lejos nadie distingue si dio la vuelta. De cerca es el último recurso, para no quedarse atorado.
        if (vecino.nivel() == Vecino.Nivel.LEJOS || tiempoTapado > TIEMPO_PARA_COLARSE) {
            colarse();
            return;
        }
        if (tiempoTapado % 100 == 0) {
            vecino.poblacion().rutas().pedir(this);
        }
        tiempoTapado += ticks;
        if (tiempoTapado % 20 == 0) {
            celdaDelante = NINGUNA;
        }
    }

    /** Lo llama la fila de rutas. Devuelve false si ya no hacía falta buscar. */
    public boolean buscarRodeo() {
        if (npc.isRemoved() || !tapado || ruta == null || rodeo.activo()) {
            return false;
        }
        rodeo.empezar(ruta, avance + VISTA + 1);
        return true;
    }

    private void colarse() {
        double hueco = rodeo.siguienteHueco(ruta, avance + VISTA + 1);
        ruta.en(hueco, 0, aqui);
        if (!nivel().isPositionEntityTicking(BlockPos.containing(aqui.x, aqui.y, aqui.z))) {
            vecino.poblacion().retirar(vecino);
            return;
        }
        npc.poner(aqui.x, Terreno.sueloCercano(nivel(), aqui.x, aqui.y, aqui.z), aqui.z, aqui.giro);
        volverALaVia(hueco);
    }

    private void volverALaVia(double nuevoAvance) {
        olvidarObstaculo();
        avance = nuevoAvance;
        carril = 0;
        desviarse(0, 2);
    }
}
