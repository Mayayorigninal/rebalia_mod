package rebalia.mod.poblacion;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import rebalia.mod.Ajustes;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Ficha;
import rebalia.mod.datos.Posicion;
import rebalia.mod.dialogo.Correcciones;
import rebalia.mod.entidad.NpcEntity;

/**
 * Todos los NPCs del servidor. Dos veces por segundo mira quién tiene un jugador cerca y le da un cuerpo;
 * a los demás se lo quita. Nada de esto se guarda en el mundo: sale de los archivos y de la hora.
 */
public final class Poblacion {
    private static final int REPARTIR_CADA = 10;
    /** Cada cuánto mira cada quien si llueve. No todos a la vez, así no corren juntos a la primera gota. */
    private static final int MIRAR_EL_CIELO_CADA = 200;
    /** Más que esto entre dos ticks no es el paso normal del tiempo: alguien durmió o usó /time. */
    private static final int SALTO = 100;
    /** Si al recargar alguien queda a más bloques que esto de donde le toca, se le lleva allá. */
    private static final double FUERA_DE_LUGAR = 8;

    private final MinecraftServer servidor;
    private final Consumo consumo = new Consumo();
    private final ColaDeRutas rutas = new ColaDeRutas();
    private final Portero portero;
    private final Difuntos difuntos;
    private final Mentes mentes;
    private final Sentidos sentidos;
    private final Map<String, Vecino> vecinos = new TreeMap<>();
    private final Map<GlobalPos, Vecino> muebles = new HashMap<>();
    private final Map<ResourceKey<Level>, Long> horas = new HashMap<>();
    private final List<Candidato> candidatos = new ArrayList<>();
    private final List<Vecino> porAparecer = new ArrayList<>();
    private Datos datos = Datos.VACIOS;
    private int ticks;

    private record Candidato(Vecino vecino, double distancia) {
    }

    public Poblacion(MinecraftServer servidor) {
        this.servidor = servidor;
        this.portero = new Portero(servidor);
        this.difuntos = Difuntos.de(servidor);
        this.mentes = Mentes.de(servidor);
        this.sentidos = new Sentidos(this, mentes);
    }

    /** La hora del mundo contada desde el primer día, que es lo que usan los planes. */
    public static long hora(Level nivel) {
        return nivel.getDayTime();
    }

    /** Cuánto avanza la hora por tick. Solo cambia con mods que alargan el día. */
    public static double ritmo(Level nivel) {
        float ritmo = nivel.getDayTimePerTick();
        return ritmo <= 0 ? 1 : ritmo;
    }

    /** Solo cambia lo que se dice, así que nadie tiene que volver a su lugar. */
    public void corregir(Correcciones correcciones) {
        datos = datos.con(correcciones);
    }

    public Datos datos() {
        return datos;
    }

    public MinecraftServer servidor() {
        return servidor;
    }

    public Consumo consumo() {
        return consumo;
    }

    public ColaDeRutas rutas() {
        return rutas;
    }

    public Portero portero() {
        return portero;
    }

    public Difuntos difuntos() {
        return difuntos;
    }

    public Mentes mentes() {
        return mentes;
    }

    public Sentidos sentidos() {
        return sentidos;
    }

    public Collection<Vecino> vecinos() {
        return vecinos.values();
    }

    public Vecino vecino(String id) {
        return vecinos.get(id);
    }

    public ServerLevel nivel(Vecino vecino) {
        return servidor.getLevel(vecino.mundo());
    }

    /**
     * Cambia los datos sin reiniciar. Quien sigue cerca de donde le toca no se mueve de golpe: camina.
     *
     * @param caminando si también camina quien quedó lejos
     */
    public void usar(Datos nuevos, boolean caminando) {
        datos = nuevos;
        for (Vecino vecino : List.copyOf(vecinos.values())) {
            if (!nuevos.fichas().containsKey(vecino.ficha().id())) {
                retirar(vecino);
                vecinos.remove(vecino.ficha().id());
            }
        }
        for (Ficha ficha : nuevos.fichas().values()) {
            Vecino vecino = vecinos.get(ficha.id());
            if (vecino == null) {
                vecinos.put(ficha.id(), new Vecino(this, ficha));
                continue;
            }
            boolean otroMundo = !vecino.ficha().mundo().equals(ficha.mundo());
            vecino.cambiarFicha(ficha);
            NpcEntity cuerpo = vecino.cuerpo();
            if (cuerpo != null && otroMundo) {
                retirar(vecino);
            } else if (cuerpo != null) {
                cuerpo.vestir();
                Posicion p = vecino.dondeLeToca(hora(cuerpo.level()), ritmo(cuerpo.level()));
                if (!caminando && cuerpo.distanceToSqr(p.x, p.y, p.z) > FUERA_DE_LUGAR * FUERA_DE_LUGAR) {
                    recolocar(vecino);
                }
            }
        }
        mentes.usar(nuevos, difuntos);
        for (Vecino vecino : vecinos.values()) {
            var suya = mentes.de(vecino);
            vecino.decidio(suya == null ? List.of() : suya.cambios());
        }
    }

    public void tick() {
        ticks++;
        notarSaltosDeHora();
        long inicio = System.nanoTime();
        portero.tick();
        long antes = System.nanoTime();
        consumo.sumar(Consumo.Parte.CAMINAR, antes - inicio);
        if (ticks % REPARTIR_CADA == 0) {
            mirarElCielo();
            difuntos.revisar(this);
            repartir();
        }
        long mitad = System.nanoTime();
        consumo.sumar(Consumo.Parte.REPARTIR, mitad - antes);
        aparecerPendientes();
        long casi = System.nanoTime();
        consumo.sumar(Consumo.Parte.APARECER, casi - mitad);
        rutas.atender(Ajustes.RUTAS_POR_TICK.get());
        consumo.sumar(Consumo.Parte.RUTAS, System.nanoTime() - casi);
        consumo.cerrarTick();
        if (ticks % Consumo.VENTANA == 0) {
            consumo.cerrarMinuto(vecinos.values());
        }
    }

    /** Si todos durmieron o alguien cambió la hora, cada quien aparece donde le toca. */
    private void notarSaltosDeHora() {
        for (ServerLevel nivel : servidor.getAllLevels()) {
            long ahora = hora(nivel);
            Long anterior = horas.put(nivel.dimension(), ahora);
            if (anterior != null && Math.abs(ahora - anterior) > SALTO) {
                vecinos.values().stream().filter(v -> nivel(v) == nivel).forEach(this::recolocar);
            }
        }
    }

    /** Lleva su cuerpo a donde le toca. Si allá no hay nadie cerca, se queda sin cuerpo. */
    public void recolocar(Vecino vecino) {
        if (vecino.cuerpo() == null || !vecino.cuerpo().isAlive()) {
            return;
        }
        ServerLevel nivel = nivel(vecino);
        Posicion p = vecino.dondeLeToca(hora(nivel), ritmo(nivel));
        if (nivel.isPositionEntityTicking(BlockPos.containing(p.x, p.y, p.z))) {
            vecino.cuerpo().caminante().colocar();
        } else {
            retirar(vecino);
        }
    }

    private void mirarElCielo() {
        int turno = ticks % MIRAR_EL_CIELO_CADA / REPARTIR_CADA;
        int numero = 0;
        for (Vecino vecino : vecinos.values()) {
            ServerLevel nivel = nivel(vecino);
            if (numero++ % (MIRAR_EL_CIELO_CADA / REPARTIR_CADA) == turno && nivel != null) {
                vecino.notarLluvia(nivel);
            }
        }
    }

    /** Decide quién tiene cuerpo y cuánto se hace por él. */
    private void repartir() {
        candidatos.clear();
        porAparecer.clear();
        double aparece = Ajustes.APARECE.get();
        double desaparece = Math.max(Ajustes.DESAPARECE.get(), aparece + 1);
        for (Vecino vecino : vecinos.values()) {
            ServerLevel nivel = nivel(vecino);
            if (nivel == null) {
                continue;
            }
            NpcEntity cuerpo = vecino.cuerpo();
            if (cuerpo != null && cuerpo.isRemoved()) {
                // Su chunk se descargó o alguien lo borró. Volverá a aparecer cuando haga falta.
                olvidarCuerpo(vecino);
                cuerpo = null;
            }
            if (cuerpo == null && vecino.falta()) {
                continue;
            }
            double distancia;
            BlockPos lugar;
            if (cuerpo != null) {
                distancia = alJugadorMasCercano(nivel, cuerpo.getX(), cuerpo.getY(), cuerpo.getZ());
                lugar = cuerpo.blockPosition();
            } else {
                Posicion p = vecino.dondeLeToca(hora(nivel), ritmo(nivel));
                distancia = alJugadorMasCercano(nivel, p.x, p.y, p.z);
                lugar = BlockPos.containing(p.x, p.y, p.z);
            }
            boolean visible = distancia < (cuerpo != null ? desaparece : aparece) && nivel.isPositionEntityTicking(lugar);
            if (visible) {
                candidatos.add(new Candidato(vecino, distancia));
            } else if (cuerpo != null) {
                retirar(vecino);
            }
        }
        candidatos.sort((a, b) -> Double.compare(orden(a), orden(b)));
        repartirNiveles();
    }

    /** Quien ya tiene cuerpo conserva su lugar aunque otro esté un poco más cerca. */
    private static double orden(Candidato candidato) {
        return candidato.distancia - (candidato.vecino.cuerpo() != null ? 8 : 0);
    }

    private void repartirNiveles() {
        int maximo = Ajustes.MAXIMO.get();
        int maximoCerca = Ajustes.MAXIMO_CERCA.get();
        double cerca = Ajustes.CERCA.get();
        int lugaresCerca = 0;
        for (int i = 0; i < candidatos.size(); i++) {
            Candidato candidato = candidatos.get(i);
            Vecino vecino = candidato.vecino;
            if (i >= maximo) {
                if (vecino.cuerpo() != null) {
                    retirar(vecino);
                }
                continue;
            }
            // Cuatro bloques de margen, para que no cambie de nivel a cada paso en el borde.
            double limite = vecino.nivel() == Vecino.Nivel.CERCA ? cerca + 4 : cerca;
            boolean estaCerca = candidato.distancia < limite && lugaresCerca < maximoCerca;
            lugaresCerca += estaCerca ? 1 : 0;
            vecino.ponerNivel(estaCerca ? Vecino.Nivel.CERCA : Vecino.Nivel.LEJOS);
            if (vecino.cuerpo() == null) {
                porAparecer.add(vecino);
            }
        }
    }

    private static double alJugadorMasCercano(ServerLevel nivel, double x, double y, double z) {
        double menor = Double.MAX_VALUE;
        for (ServerPlayer jugador : nivel.players()) {
            menor = Math.min(menor, jugador.distanceToSqr(x, y, z));
        }
        return Math.sqrt(menor);
    }

    /** Unos cuantos por tick, primero los más cercanos. */
    private void aparecerPendientes() {
        int cuantos = Math.min(porAparecer.size(), Ajustes.APARECEN_POR_TICK.get());
        List<Vecino> turno = porAparecer.subList(0, cuantos);
        for (Vecino vecino : turno) {
            ServerLevel nivel = nivel(vecino);
            NpcEntity cuerpo = new NpcEntity(nivel, vecino);
            vecino.ponerCuerpo(cuerpo);
            cuerpo.caminante().colocar();
            if (!nivel.addFreshEntity(cuerpo)) {
                olvidarCuerpo(vecino);
            }
        }
        turno.clear();
    }

    /** Le quita el cuerpo. Su día sigue corriendo. */
    public void retirar(Vecino vecino) {
        NpcEntity cuerpo = vecino.cuerpo();
        if (cuerpo != null) {
            cuerpo.caminante().irse();
            olvidarCuerpo(vecino);
            cuerpo.discard();
        }
    }

    private void olvidarCuerpo(Vecino vecino) {
        muebles.values().removeIf(dueno -> dueno == vecino);
        vecino.ponerCuerpo(null);
    }

    public void retirarATodos() {
        vecinos.values().forEach(this::retirar);
        rutas.vaciar();
        portero.cerrarTodas();
    }

    // ---- Camas y asientos ----

    public void ocupar(ServerLevel nivel, BlockPos mueble, Vecino vecino) {
        muebles.put(GlobalPos.of(nivel.dimension(), mueble), vecino);
    }

    public void desocupar(ServerLevel nivel, BlockPos mueble) {
        muebles.remove(GlobalPos.of(nivel.dimension(), mueble));
    }

    public boolean estaLibre(ServerLevel nivel, BlockPos mueble) {
        return !muebles.containsKey(GlobalPos.of(nivel.dimension(), mueble));
    }

    /** Quién está usando esa cama o asiento, o null. */
    public Vecino ocupante(Level nivel, BlockPos mueble) {
        return muebles.get(GlobalPos.of(nivel.dimension(), mueble));
    }
}
