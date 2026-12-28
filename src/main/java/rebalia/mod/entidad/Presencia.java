package rebalia.mod.entidad;

import it.unimi.dsi.fastutil.HashCommon;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import rebalia.mod.datos.Actividad;

/**
 * Los gestos de un NPC y lo que está diciendo. Solo existe en la computadora de cada jugador. Lo que hace mientras espera
 * sale del reloj del mundo y de quién es, así que todos ven lo mismo sin que el servidor mande nada.
 */
public final class Presencia {
    /** Ticks que tarda en pasar de un gesto a otro. */
    private static final float CAMBIO = 6;
    /** Cada cuánto escoge qué hacer mientras espera, y cuánto le dura cada cosa. */
    private static final int TURNO = 300;
    private static final int DURA_UN_BRAZO = 170;
    private static final int DURA_RASCARSE = 45;
    private static final int DURA_EL_SEMBLANTE = 110;
    private static final int DURA_EL_SALUDO = 36;
    private static final float GIRO_DEL_CUERPO = 10;

    private final NpcEntity npc;
    private Gesto gesto = Gesto.NINGUNO;
    private Gesto anterior = Gesto.NINGUNO;
    private int desde;
    private int desdeElAnterior;

    private Component dice;
    private int empezoADecir;
    private int terminaDeDecir;
    private boolean saluda;
    private int conQuien = -1;
    private int hastaCuando;
    private float giro;
    private boolean bajoLaLluvia;

    private Integer aprecio;
    private int flecha;
    private int hastaCuandoLaFlecha;

    /** Si se dibuja con codos y rodillas. Lo decide quien lo dibuja, según la distancia. */
    public boolean conCodos;
    /** Si se dibuja su globo. */
    public boolean conGlobo;

    Presencia(NpcEntity npc) {
        this.npc = npc;
    }

    /** Llegó algo que decir. */
    public void decir(Component texto, int ticks, boolean esSaludo, int aQuien) {
        dice = texto;
        empezoADecir = npc.tickCount;
        terminaDeDecir = npc.tickCount + ticks;
        saluda = esSaludo;
        atender(aQuien, ticks);
    }

    /** Otro NPC le habla: voltea a verlo. */
    public void atender(int aQuien, int ticks) {
        conQuien = aQuien;
        hastaCuando = npc.tickCount + ticks;
    }

    /** Llegó cuánto quiere a quien juega aquí. */
    public void querer(int nivel, int haciaDonde, int ticks) {
        aprecio = nivel;
        if (haciaDonde != 0) {
            flecha = haciaDonde;
            hastaCuandoLaFlecha = npc.tickCount + ticks;
        }
    }

    /** De -10 a 10, o null si no tiene mente. */
    public Integer aprecio() {
        return aprecio;
    }

    /** 1 si subió, -1 si bajó. */
    public int flecha() {
        return flecha;
    }

    /** Ticks que le faltan a la flecha para irse. */
    public int quedaDeFlecha() {
        return hastaCuandoLaFlecha - npc.tickCount;
    }

    /** Lo que está diciendo, o null. */
    public Component dice() {
        return npc.tickCount < terminaDeDecir ? dice : null;
    }

    /** Cuánto lleva abierto o le falta para cerrarse al globo, de 0 a 1. */
    public float globo(float parcial) {
        float edad = npc.tickCount + parcial;
        return Mth.clamp(Math.min(edad - empezoADecir, terminaDeDecir - edad) / 4, 0, 1);
    }

    /** Con quién habla, si no es con nadie en especial, null. */
    Entity conQuien() {
        return npc.tickCount < hastaCuando && conQuien >= 0 ? npc.level().getEntity(conQuien) : null;
    }

    /** Cuánto gira el cuerpo para hablar de frente, sobre lo que dice el servidor. */
    float giro() {
        return giro;
    }

    void tick() {
        boolean camina = npc.walkAnimation.speed() > 0.05f;
        if ((npc.tickCount + npc.getId()) % 10 == 0) {
            bajoLaLluvia = npc.level().isRainingAt(BlockPos.containing(npc.getEyePosition()).above());
        }
        Gesto toca = toca(camina);
        if (toca != gesto) {
            anterior = gesto;
            desdeElAnterior = desde;
            gesto = toca;
            desde = npc.tickCount;
        }
        girar(camina);
    }

    private void girar(boolean camina) {
        Entity otro = conQuien();
        boolean puede = !camina && npc.getPose() == Pose.STANDING && !npc.estaSentado() && esperando() && !npc.atiende();
        float hacia = otro == null || !puede ? 0
                : Mth.wrapDegrees((float) (Mth.atan2(otro.getZ() - npc.getZ(), otro.getX() - npc.getX()) * Mth.RAD_TO_DEG) - 90
                        - npc.getYRot());
        giro = Mth.approach(giro, hacia, GIRO_DEL_CUERPO);
    }

    private boolean esperando() {
        return npc.actividad() == Actividad.ESPERAR || npc.actividad() == Actividad.PASEAR;
    }

    private Gesto toca(boolean camina) {
        if (npc.getPose() == Pose.SLEEPING) {
            return Gesto.NINGUNO;
        }
        switch (npc.animo()) {
            case PELEA -> {
                // Los brazos los mueve lo que lleva: la espada, el arco o el escudo.
                return Gesto.NINGUNO;
            }
            case HUYE -> {
                return Gesto.HUIR;
            }
            case AVISA -> {
                return Gesto.AVISAR;
            }
            case ACUDE -> {
                return Gesto.ACUDIR;
            }
            case SE_ESCONDE -> {
                return Gesto.ESCONDERSE;
            }
            case SUPLICA -> {
                return Gesto.SUPLICAR;
            }
            default -> { }
        }
        if (dice() != null) {
            return saluda && npc.tickCount - empezoADecir < DURA_EL_SALUDO ? Gesto.SALUDAR : Gesto.HABLAR;
        }
        if (npc.atiende() || conQuien() != null) {
            return Gesto.ESCUCHAR;
        }
        if (!camina && npc.actividad() == Actividad.TRABAJAR) {
            return Gesto.TRABAJAR;
        }
        if (!camina && npc.actividad() == Actividad.COMER) {
            return Gesto.COMER;
        }
        long reloj = reloj();
        long azar = azar(reloj / TURNO);
        int van = (int) (reloj % TURNO);
        if (bajoLaLluvia) {
            // Algunos ratos se resignan a mojarse.
            return azar % 10 < 7 ? Gesto.CUBRIRSE : Gesto.NINGUNO;
        }
        if (camina) {
            return Gesto.NINGUNO;
        }
        boolean brazosLibres = !npc.estaSentado() && npc.getMainHandItem().isEmpty();
        int cual = (int) (azar % 100);
        Gesto semblante = de(npc.semblante());
        if (semblante != Gesto.NINGUNO && esperando() && brazosLibres && (azar / 100) % 2 == 0) {
            return van < DURA_EL_SEMBLANTE ? semblante : Gesto.NINGUNO;
        }
        if (cual < 50) {
            return brazosLibres && van < DURA_UN_BRAZO ? cual < 30 ? Gesto.CRUZAR_BRAZOS : Gesto.MANOS_EN_LA_CINTURA : Gesto.NINGUNO;
        }
        return cual < 70 && van < DURA_RASCARSE ? Gesto.RASCARSE : Gesto.NINGUNO;
    }

    private static Gesto de(Semblante semblante) {
        return switch (semblante) {
            case ALEGRIA -> Gesto.ALEGRIA;
            case TRISTEZA -> Gesto.TRISTEZA;
            case ENOJO -> Gesto.ENOJO;
            case MIEDO -> Gesto.MIEDO;
            case VERGUENZA -> Gesto.VERGUENZA;
            case NINGUNO -> Gesto.NINGUNO;
        };
    }

    /** El del mundo, corrido distinto para cada quien. */
    long reloj() {
        return npc.level().getGameTime() + (npc.getUUID().getLeastSignificantBits() & 0xFFFF);
    }

    /** Un número al azar, desde 0, que es el mismo en todas las computadoras. */
    long azar(long turno) {
        return HashCommon.murmurHash3(npc.getUUID().getLeastSignificantBits() + turno) >>> 1;
    }

    // ---- Para dibujarlo ----

    public Gesto gesto() {
        return gesto;
    }

    /** El que estaba haciendo antes, que se va quitando mientras entra el otro. */
    public Gesto gestoAnterior() {
        return anterior;
    }

    /** De 0 a 1, qué tanto entró el gesto de ahora. */
    public float entrada(float edad) {
        return Mth.clamp((edad - desde) / CAMBIO, 0, 1);
    }

    /** Segundos que lleva haciéndolo. Dos herreros no empiezan a la vez, para que no golpeen juntos. */
    public float segundos(float edad) {
        return Math.max(0, edad - desde) / 20 + (gesto == Gesto.TRABAJAR ? desfase() : 0);
    }

    private float desfase() {
        return (npc.getUUID().getLeastSignificantBits() & 0xFF) / 20f;
    }

    public float segundosDelAnterior(float edad) {
        return Math.max(0, edad - desdeElAnterior) / 20 + (anterior == Gesto.TRABAJAR ? desfase() : 0);
    }
}
