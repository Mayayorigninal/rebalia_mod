package rebalia.mod.entidad;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import rebalia.mod.RebaliaMod;
import rebalia.mod.Registros;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Faena;
import rebalia.mod.editor.Editores;
import rebalia.mod.editor.Mesa;
import rebalia.mod.datos.Ficha;
import rebalia.mod.poblacion.Vecino;

/**
 * El cuerpo visible de un NPC. Es una copia: quien manda es su {@link Vecino}, que existe aunque nadie lo vea.
 *
 * <p>Casi siempre va «sobre rieles»: el {@link Caminante} lo mueve por los caminos marcados sin usar la física
 * ni la inteligencia de Minecraft, que son lo caro de una criatura normal. El tick completo de Minecraft solo
 * corre cuando hace falta: al nacer, con efectos, en llamas, o al rodear un obstáculo.
 */
public final class NpcEntity extends PathfinderMob {
    private static final EntityDataAccessor<Apariencia> APARIENCIA =
            SynchedEntityData.defineId(NpcEntity.class, Registros.APARIENCIA.get());
    private static final EntityDataAccessor<Byte> ACTIVIDAD =
            SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.BYTE);

    private static final EntityDataAccessor<Byte> FAENA = SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<String> QUE_HACE =
            SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.STRING);

    /** Van en el mismo número que la actividad, para mandar un solo aviso. */
    private static final int SENTADO = 0x40;
    private static final int ATIENDE = 0x20;

    private Vecino vecino;
    private Caminante caminante;
    private int ticksCompletos = 2;
    /** Solo en el cliente: si está entre los más cercanos que se dibujan. */
    public boolean seDibuja = true;
    private final Pasos pasos = new Pasos();
    private final Presencia presencia = new Presencia(this);
    private final Mirada mirada = new Mirada();

    public NpcEntity(EntityType<? extends NpcEntity> tipo, Level nivel) {
        super(tipo, nivel);
        ((GroundPathNavigation) getNavigation()).setCanOpenDoors(true);
        for (EquipmentSlot parte : EquipmentSlot.values()) {
            // Lo que lleva en la mano es de adorno: no debe terminar en el inventario de nadie.
            setDropChance(parte, 0);
        }
    }

    /** El cuerpo de ese vecino. Todavía hay que colocarlo y agregarlo al mundo. */
    public NpcEntity(Level nivel, Vecino vecino) {
        this(Registros.NPC.get(), nivel);
        this.vecino = vecino;
        this.caminante = new Caminante(this, vecino);
        setUUID(vecino.uuid());
        vestir();
    }

    /** Uno que no está en ningún lado, solo para dibujar su retrato. */
    public static NpcEntity deAdorno(Level nivel, Apariencia apariencia) {
        NpcEntity npc = new NpcEntity(Registros.NPC.get(), nivel);
        npc.posar(apariencia);
        return npc;
    }

    /** Le cambia el cuerpo y la ropa a uno de adorno. */
    public void posar(Apariencia apariencia) {
        entityData.set(APARIENCIA, apariencia);
        refreshDimensions();
    }

    public static AttributeSupplier.Builder atributos() {
        return Mob.createMobAttributes().add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.MAX_HEALTH, 20);
    }

    /** Copia del archivo lo que se ve: nombre, cuerpo y ropa. */
    public void vestir() {
        entityData.set(APARIENCIA, vecino.ficha().apariencia());
        setCustomName(Component.literal(vecino.ficha().nombre()));
        refreshDimensions();
        caminante.anunciar();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder datos) {
        super.defineSynchedData(datos);
        datos.define(APARIENCIA, AparienciaEnRed.NINGUNA);
        datos.define(ACTIVIDAD, (byte) Actividad.ESPERAR.ordinal());
        datos.define(FAENA, (byte) 0);
        datos.define(QUE_HACE, "");
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> cual) {
        super.onSyncedDataUpdated(cual);
        if (APARIENCIA.equals(cual)) {
            refreshDimensions();
        }
    }

    public Vecino vecino() {
        return vecino;
    }

    public Caminante caminante() {
        return caminante;
    }

    public Apariencia apariencia() {
        return entityData.get(APARIENCIA);
    }

    /** Lo que está haciendo en su lugar. Mientras camina es {@link Actividad#PASEAR}. */
    public Actividad actividad() {
        return Actividad.conNumero(entityData.get(ACTIVIDAD) & ~(SENTADO | ATIENDE));
    }

    /** Cómo trabaja, si trabaja. */
    public Faena faena() {
        return Faena.conNumero(entityData.get(FAENA));
    }

    /** Lo que se lee bajo su nombre, como «Panadera, va a comer». Puede estar vacío. */
    public String queHace() {
        return entityData.get(QUE_HACE);
    }

    void anunciar(Faena faena, String queHace) {
        entityData.set(FAENA, (byte) faena.ordinal());
        entityData.set(QUE_HACE, queHace);
    }

    /** Si un jugador habla con él. */
    public boolean atiende() {
        return (entityData.get(ACTIVIDAD) & ATIENDE) != 0;
    }

    void ponerAtencion(boolean atiende) {
        int resto = entityData.get(ACTIVIDAD) & ~ATIENDE;
        entityData.set(ACTIVIDAD, (byte) (atiende ? resto | ATIENDE : resto));
    }

    /** Sus gestos y lo que dice. Solo cambia en el cliente. */
    public Presencia presencia() {
        return presencia;
    }

    public boolean estaSentado() {
        return (entityData.get(ACTIVIDAD) & SENTADO) != 0;
    }

    void ponerActividad(Actividad actividad, boolean sentado) {
        entityData.set(ACTIVIDAD, (byte) (actividad.ordinal() | (sentado ? SENTADO : 0)));
    }

    void tomar(String objeto) {
        ResourceLocation id = objeto == null || objeto.equals(Ficha.NADA) ? null : ResourceLocation.tryParse(objeto);
        var item = id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        ItemStack actual = getMainHandItem();
        if (item == null ? !actual.isEmpty() : !actual.is(item)) {
            setItemSlot(EquipmentSlot.MAINHAND, item == null ? ItemStack.EMPTY : new ItemStack(item));
            // El objeto se anuncia a los jugadores dentro del tick completo.
            pedirTickCompleto();
        }
    }

    void pedirTickCompleto() {
        ticksCompletos = Math.max(ticksCompletos, 1);
    }

    @Override
    public void tick() {
        if (level().isClientSide) {
            super.tick();
            presencia.tick();
            mirada.tick(this);
            pasos.tick(this);
            return;
        }
        if (vecino == null || vecino.cuerpo() != this) {
            discard();
            return;
        }
        long antes = System.nanoTime();
        if (ticksCompletos > 0 || caminante.vaSuelto() || !getActiveEffects().isEmpty() || isOnFire() || isPassenger()
                || isDeadOrDying()) {
            ticksCompletos--;
            super.tick();
        }
        if (isAlive()) {
            caminante.tick();
        }
        vecino.anotarGasto(System.nanoTime() - antes);
    }

    /** Lo coloca sin física, con el cuerpo y la cabeza hacia el mismo lado. */
    void poner(double x, double y, double z, float giro) {
        setPos(x, y, z);
        girar(giro);
        setOnGround(true);
    }

    void girar(float giro) {
        setYRot(giro);
        setXRot(0);
        yBodyRot = giro;
        yHeadRot = giro;
    }

    @Override
    public void travel(Vec3 direccion) {
        // Sobre rieles no hay física. En el cliente aquí se calcula la animación de caminar.
        if (level().isClientSide || caminante.vaSuelto()) {
            super.travel(direccion);
        }
    }

    @Override
    protected void pushEntities() {
        // El empujón al jugador lo calcula el cliente de ese jugador. Aquí no hace falta buscar a quién empujar.
        if (level().isClientSide) {
            super.pushEntities();
        }
    }

    @Override
    public void push(double x, double y, double z) {
        // Nadie saca a un NPC de su camino a empujones.
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public void checkDespawn() {
        // Aparecer y desaparecer lo decide la población.
    }

    @Override
    public boolean isInvulnerableTo(DamageSource origen) {
        return !origen.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(origen);
    }

    @Override
    public InteractionResult interactAt(Player jugador, Vec3 lugar, InteractionHand mano) {
        // El clic se atiende aquí y no llega a lo que Minecraft hace con un animal: una etiqueta no lo renombra.
        if (mano == InteractionHand.MAIN_HAND && vecino != null && jugador instanceof ServerPlayer quien) {
            if (quien.isShiftKeyDown() && Editores.puede(quien)) {
                Mesa.abrir(quien, vecino.poblacion().datos().archivoDelNpc(vecino.ficha().id()));
            } else {
                RebaliaMod.charlas().tocar(quien, vecino);
            }
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected boolean canRide(Entity vehiculo) {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean conPasajeros) {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag etiqueta) {
        // Nada suyo vive en el mundo.
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose postura) {
        Apariencia apariencia = apariencia();
        return getType().getDimensions().scale(Math.min(apariencia.ancho(), 1.2f), apariencia.estatura());
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                // El cuerpo mira a donde dice el servidor. La cabeza la mueve Mirada.
                yBodyRot = getYRot() + presencia.giro();
            }
        };
    }

    void acostar(BlockPos cama, float giro) {
        setSleepingPos(cama);
        setPose(Pose.SLEEPING);
        poner(cama.getX() + 0.5, cama.getY() + 0.6875, cama.getZ() + 0.5, giro);
    }

    void acostarEnElSuelo() {
        setPose(Pose.SLEEPING);
    }

    void parar() {
        if (getPose() == Pose.SLEEPING) {
            clearSleepingPos();
            setPose(Pose.STANDING);
        }
    }
}
