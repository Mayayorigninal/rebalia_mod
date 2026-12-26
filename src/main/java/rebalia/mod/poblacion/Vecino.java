package rebalia.mod.poblacion;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import rebalia.mod.datos.Ficha;
import rebalia.mod.datos.Posicion;
import rebalia.mod.datos.Semilla;
import rebalia.mod.entidad.NpcEntity;
import rebalia.mod.rutina.Plan;
import rebalia.mod.rutina.Planificador;

/** Un NPC del servidor, lo vea alguien o no. Su cuerpo aparece y desaparece; su día sigue igual. */
public final class Vecino {
    /** Cuánto se hace por él, según a qué distancia está el jugador más cercano. */
    public enum Nivel { CERCA, LEJOS, SIMULADO }

    private final Poblacion poblacion;
    private final Posicion calculada = new Posicion();
    private Ficha ficha;
    private ResourceKey<Level> mundo;
    private double carril;
    private Plan plan;
    private NpcEntity cuerpo;
    private Nivel nivel = Nivel.LEJOS;
    private long gasto;
    private boolean lluvia;
    private ServerPlayer oyente;
    private int oyenteHasta;

    Vecino(Poblacion poblacion, Ficha ficha) {
        this.poblacion = poblacion;
        cambiarFicha(ficha);
    }

    void cambiarFicha(Ficha nueva) {
        ficha = nueva;
        plan = null;
        mundo = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(nueva.mundo()));
        // Todos van por su derecha, unos más pegados al centro que otros. Así dos que se cruzan no chocan.
        carril = 0.2 + Semilla.azar(nueva.id(), 5).nextDouble() * 0.35;
    }

    public Ficha ficha() {
        return ficha;
    }

    public Poblacion poblacion() {
        return poblacion;
    }

    ResourceKey<Level> mundo() {
        return mundo;
    }

    public double carril() {
        return carril;
    }

    /** Siempre el mismo para el mismo id, así otros mods lo reconocen cuando vuelve a aparecer. */
    public UUID uuid() {
        return UUID.nameUUIDFromBytes(("rebalia_mod:" + ficha.id()).getBytes(StandardCharsets.UTF_8));
    }

    /** Su plan para ese momento. Se calcula una vez por día, y otra si empieza o deja de llover. */
    public Plan plan(long hora, double ritmo) {
        boolean sirve = plan != null && plan.sirve(hora, ritmo);
        if (!sirve || plan.lluvia() != lluvia) {
            plan = Planificador.planear(ficha, poblacion.datos(), hora, ritmo, lluvia, sirve ? plan : null);
        }
        return plan;
    }

    /** Se entera de si llueve donde vive. */
    void notarLluvia(ServerLevel nivel) {
        lluvia = false;
        if (nivel.isRaining()) {
            var punto = poblacion.datos().caminos().punto(ficha.pasos().getFirst().puntos().getFirst());
            BlockPos lugar = BlockPos.containing(punto.x(), punto.y(), punto.z());
            // En el desierto no llueve, y la nieve no moja.
            lluvia = nivel.getBiome(lugar).value().getPrecipitationAt(lugar) == Biome.Precipitation.RAIN;
        }
    }

    /** Dónde le toca estar según su agenda, aunque no tenga cuerpo. */
    public Posicion dondeLeToca(long hora, double ritmo) {
        return plan(hora, ritmo).posicion(hora, carril, calculada);
    }

    public NpcEntity cuerpo() {
        return cuerpo;
    }

    void ponerCuerpo(NpcEntity nuevo) {
        cuerpo = nuevo;
    }

    public Nivel nivel() {
        return cuerpo == null ? Nivel.SIMULADO : nivel;
    }

    void ponerNivel(Nivel nuevo) {
        nivel = nuevo;
    }

    /** Se queda con ese jugador hasta el próximo tick. Una charla lo pide en cada uno, así nunca se queda parado de más. */
    public void atender(ServerPlayer jugador) {
        int ahora = jugador.server.getTickCount();
        if (oyente == null || oyente == jugador || ahora > oyenteHasta) {
            oyente = jugador;
            oyenteHasta = ahora + 1;
        }
    }

    /** Con quién habla, o null si sigue con su día. */
    public ServerPlayer oyente() {
        if (oyente != null && oyente.server.getTickCount() > oyenteHasta) {
            oyente = null;
        }
        return oyente;
    }

    /** Nanosegundos que gastó su cuerpo en este tick. */
    public void anotarGasto(long nanos) {
        gasto += nanos;
        poblacion.consumo().sumar(Consumo.Parte.CAMINAR, nanos);
    }

    long tomarGasto() {
        long total = gasto;
        gasto = 0;
        return total;
    }
}
