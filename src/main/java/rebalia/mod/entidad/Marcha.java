package rebalia.mod.entidad;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import rebalia.mod.datos.Posicion;
import rebalia.mod.datos.Punto;
import rebalia.mod.datos.Ruta;
import rebalia.mod.poblacion.Portero;
import rebalia.mod.poblacion.Vecino;

/**
 * Lleva el cuerpo por su ruta como un tren por su vía: solo pregunta a qué altura está el suelo y si puede
 * pasar por el siguiente bloque. Si algo tapa el camino, se suelta de la vía, lo rodea y vuelve a ella.
 */
public final class Marcha {
    /** A cuántos bloques ve venir una puerta o un obstáculo. */
    private static final double VISTA = 0.8;
    /** A cuántos bloques empieza a rodear a un jugador que le estorba, y cuánto espacio le deja. */
    private static final double VER_JUGADOR = 3;
    private static final double ESPACIO = 0.95;
    private static final int PACIENCIA = 60;
    /** Por la orilla del camino solo se pisa lo que está casi al mismo nivel: nadie se sube a una silla. */
    private static final double ESCALON = 0.6;
    /** Si le falta más que esto para llegar a su carril, se hace a un lado antes de seguir. Y de a cuánto prueba. */
    private static final double DE_LADO = 0.7;
    private static final int TIEMPO_PARA_COLARSE = 300;
    private static final long NINGUNA = Long.MIN_VALUE;

    private final NpcEntity npc;
    private final Vecino vecino;
    private final Rodeo rodeo;
    private final Posicion aqui = new Posicion();
    private final Posicion delante = new Posicion();

    /** Por dónde va, o null si está quieto en un lugar. */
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

    Marcha(NpcEntity npc, Vecino vecino) {
        this.npc = npc;
        this.vecino = vecino;
        this.rodeo = new Rodeo(npc);
    }

    private ServerLevel nivel() {
        return (ServerLevel) npc.level();
    }

    Ruta ruta() {
        return ruta;
    }

    /** Si anda fuera de la vía, con la física normal de Minecraft. */
    boolean vaSuelta() {
        return rodeo.activo();
    }

    void empezar(Ruta nueva, double desde) {
        olvidarObstaculo();
        ruta = Puertas.deFrente(nivel(), nueva);
        avance = desde;
        carrilMeta = ruta.carril(desde, vecino.lado());
        desviadoHasta = 0;
        sinEsperarHasta = 0;
    }

    /** Pone el cuerpo en la ruta, sin caminar hasta ella. */
    void colocar() {
        carril = ruta.carril(avance, vecino.lado());
        ruta.en(avance, carril, aqui);
        if (!Terreno.cabe(nivel(), aqui.x, Terreno.sueloCercano(nivel(), aqui.x, aqui.y, aqui.z), aqui.z)) {
            carril = 0;
            avance = rodeo.siguienteHueco(ruta, avance);
            ruta.en(avance, carril, aqui);
        }
        npc.poner(aqui.x, Terreno.sueloCercano(nivel(), aqui.x, aqui.y, aqui.z), aqui.z, aqui.giro);
    }

    /** Llegó a su lugar. */
    void terminar() {
        olvidarObstaculo();
        ruta = null;
    }

    /** Quien se retrasó por ceder el paso o rodear algo aprieta un poco el paso. */
    void apurarseSiFaltanMasDe(double bloques) {
        prisa = ruta.largo() - avance > Math.max(0, bloques) + 1.5 ? 1.25 : 1;
    }

    /** La siguiente esquina de su ruta que tiene nombre en los caminos. */
    Punto proximaEsquina() {
        int siguiente = Math.min(ruta.tramo(avance) + 1, ruta.puntos().size() - 1);
        while (ruta.puntos().get(siguiente).nombre().isEmpty()) {
            siguiente++;
        }
        return ruta.puntos().get(siguiente);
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

    /** Un paso de esa cantidad de ticks. Devuelve true si con él llega al final. */
    boolean avanzar(int ticks) {
        if (espera > 0) {
            espera -= ticks;
            return false;
        }
        // Quien va por la orilla de una calle ancha y topa con algo primero se hace a un lado, y casi no avanza.
        boolean deLado = avance <= desviadoHasta && Math.abs(carril - carrilMeta) > DE_LADO;
        double nuevo = avance + vecino.ficha().velocidad() * prisa * ticks * (deLado ? 0.3 : 1);
        carril = Mth.approach((float) carril, (float) carrilMeta, (deLado ? 0.11f : 0.08f) * ticks);
        mirarDelante(Math.min(Math.max(avance + VISTA, nuevo), ruta.largo()));
        if (tapado) {
            esperarHueco(ticks);
            return false;
        }
        if (nuevo >= ruta.largo()) {
            return true;
        }
        ruta.en(nuevo, carril, aqui);
        if (saleDeLoCargado()) {
            vecino.poblacion().retirar(vecino);
            return false;
        }
        noSaltar(vecino.ficha().velocidad() * prisa * ticks * 2);
        double suelo = Terreno.suelo(nivel(), aqui.x, aqui.z, npc.getY() + Terreno.SUBE, npc.getY() - Terreno.BAJA);
        avance = nuevo;
        npc.poner(aqui.x, Double.isNaN(suelo) ? npc.getY() : suelo, aqui.z,
                Mth.approachDegrees(npc.getYRot(), aqui.giro, 20 * ticks));
        return false;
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

    /** Revisa el lugar al que va a llegar. Solo mira de nuevo cuando cambia de celda. */
    private void mirarDelante(double hasta) {
        if (avance > desviadoHasta) {
            carrilMeta = ruta.carril(hasta, vecino.lado());
        }
        ruta.en(hasta, carrilMeta, delante);
        if (celda(delante) == celdaDelante) {
            return;
        }
        double desnivel = desnivel(delante, carrilMeta != 0);
        if (carrilMeta != 0 && !(Math.abs(desnivel) < ESCALON)) {
            desnivel = masAlCentro(hasta, desnivel);
        }
        tapado = Double.isNaN(desnivel);
        celdaDelante = celda(delante);
        if (!tapado) {
            tiempoTapado = 0;
        }
    }

    /** Por la orilla no cabe, o tendría que treparse a algo: prueba cada vez más cerca del centro del camino. */
    private double masAlCentro(double hasta, double desnivel) {
        for (double otro = carrilMeta - DE_LADO; otro > DE_LADO; otro -= DE_LADO) {
            ruta.en(hasta, otro, delante);
            double suyo = desnivel(delante, true);
            if (Math.abs(suyo) < ESCALON) {
                desviarse(otro, 4);
                return suyo;
            }
        }
        ruta.en(hasta, 0, delante);
        double alCentro = desnivel(delante, false);
        if (Double.isNaN(desnivel) || Math.abs(alCentro) < Math.abs(desnivel)) {
            desviarse(0, 4);
            return alCentro;
        }
        ruta.en(hasta, carrilMeta, delante);
        return desnivel;
    }

    /** Las celdas miden medio bloque. Si midieran uno, no vería las cercas, que solo ocupan el centro. */
    private long celda(Posicion posicion) {
        return BlockPos.asLong(Mth.floor(posicion.x * 2), Mth.floor(npc.getY() + 0.2), Mth.floor(posicion.z * 2));
    }

    /** Cuánto sube o baja el suelo para llegar ahí, o NaN si no se puede pasar. Si hay una puerta, la abre. */
    private double desnivel(Posicion p, boolean holgado) {
        double suelo = Terreno.suelo(nivel(), p.x, p.z, npc.getY() + Terreno.SUBE, npc.getY() - Terreno.BAJA);
        if (Double.isNaN(suelo)) {
            return suelo;
        }
        double haciaX = -Mth.sin(p.giro * Mth.DEG_TO_RAD);
        double haciaZ = Mth.cos(p.giro * Mth.DEG_TO_RAD);
        // También las de aquí a allá: pudo aparecer junto a una, o un jugador se la cerró mientras la cruzaba.
        Portero portero = vecino.poblacion().portero();
        portero.abrir(npc, npc.getX(), npc.getY(), npc.getZ());
        portero.abrir(npc, (npc.getX() + p.x) / 2, npc.getY(), (npc.getZ() + p.z) / 2);
        portero.abrir(npc, p.x, suelo, p.z);
        portero.abrir(npc, p.x + haciaX * Terreno.DELANTE, suelo, p.z + haciaZ * Terreno.DELANTE);
        return Terreno.alPasar(nivel(), p.x, npc.getY(), p.z, suelo, haciaX, haciaZ, holgado) - npc.getY();
    }

    private void desviarse(double nuevoCarril, double cuantosBloques) {
        carrilMeta = nuevoCarril;
        desviadoHasta = avance + cuantosBloques;
    }

    /** Si un jugador le estorba, lo rodea. Si no hay por dónde, espera hasta 3 segundos y sigue de frente. */
    void cederElPaso() {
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
        if (Math.abs(desnivel(delante, false)) < ESCALON) {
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

    /** Se detiene a hablar. Si iba rodeando algo, buscará de nuevo por dónde al terminar. */
    void detenerse() {
        rodeo.cancelar();
        celdaDelante = NINGUNA;
    }

    private void esperarHueco(int ticks) {
        // De lejos nadie distingue si dio la vuelta. De cerca es el último recurso, para no quedarse atorado.
        if (vecino.nivel() == Vecino.Nivel.LEJOS || tiempoTapado > TIEMPO_PARA_COLARSE) {
            colarse();
            return;
        }
        if (tiempoTapado % 100 == 0) {
            vecino.poblacion().rutas().pedir(this::buscarRodeo);
        }
        tiempoTapado += ticks;
        if (tiempoTapado % 20 == 0) {
            celdaDelante = NINGUNA;
        }
    }

    /** Lo llama la fila de rutas. Devuelve false si ya no hacía falta buscar. */
    private boolean buscarRodeo() {
        if (npc.isRemoved() || !tapado || ruta == null || rodeo.activo()) {
            return false;
        }
        rodeo.empezar(ruta, avance + VISTA + 1);
        return true;
    }

    /** Un tick fuera de la vía. */
    void rodear() {
        double vuelta = rodeo.seguir();
        if (!Double.isNaN(vuelta)) {
            volverALaVia(vuelta);
        } else if (!rodeo.activo()) {
            celdaDelante = NINGUNA;
        }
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
