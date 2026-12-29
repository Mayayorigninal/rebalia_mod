package rebalia.mod;

import java.util.List;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.celular.ObjetoCelular;
import rebalia.mod.charla.BloqueBuzon;
import rebalia.mod.charla.CartasGuardadas;
import rebalia.mod.charla.HistorialGuardado;
import rebalia.mod.charla.MemoriaGuardada;
import rebalia.mod.dialogo.Cartas;
import rebalia.mod.dialogo.Historial;
import rebalia.mod.dialogo.Memoria;
import rebalia.mod.dinero.Cuenta;
import rebalia.mod.dinero.Monedas;
import rebalia.mod.dinero.Reservados;
import rebalia.mod.entidad.AparienciaEnRed;
import rebalia.mod.entidad.NpcEntity;
import rebalia.mod.mercado.BloqueCajero;
import rebalia.mod.mercado.DineroGuardado;
import rebalia.mod.mercado.Moneda;

/** Todo lo que el mod agrega a los registros del juego. */
public final class Registros {
    private static final DeferredRegister<EntityType<?>> ENTIDADES =
            DeferredRegister.create(Registries.ENTITY_TYPE, RebaliaMod.ID);
    private static final DeferredRegister<EntityDataSerializer<?>> SERIALIZADORES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ENTITY_DATA_SERIALIZERS, RebaliaMod.ID);

    /** No se guarda en el mundo ni se invoca con /summon: los NPCs salen siempre de sus archivos. */
    public static final DeferredHolder<EntityType<?>, EntityType<NpcEntity>> NPC = ENTIDADES.register("npc",
            () -> EntityType.Builder.<NpcEntity>of(NpcEntity::new, MobCategory.MISC)
                    .sized(0.6f, 1.8f).eyeHeight(1.62f).noSave().noSummon()
                    .clientTrackingRange(6).updateInterval(3)
                    .build(RebaliaMod.ID + ":npc"));

    public static final Supplier<EntityDataSerializer<Apariencia>> APARIENCIA = SERIALIZADORES.register("apariencia",
            () -> EntityDataSerializer.forValueType(AparienciaEnRed.CODEC));

    private static final DeferredRegister<AttachmentType<?>> DATOS_ANEXOS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, RebaliaMod.ID);

    /** Lo que los NPCs recuerdan de cada jugador. */
    public static final Supplier<AttachmentType<Memoria>> MEMORIA = DATOS_ANEXOS.register("memoria",
            () -> AttachmentType.builder(() -> new Memoria())
                    .serialize(MemoriaGuardada.DE_UN_JUGADOR, memoria -> !memoria.todo().isEmpty()).copyOnDeath().build());

    /** El dinero de cada jugador. Va en su archivo, junto a su inventario, para que los dos se guarden a la vez. */
    public static final Supplier<AttachmentType<Cuenta>> CUENTA = DATOS_ANEXOS.register("cuenta",
            () -> AttachmentType.builder(() -> new Cuenta())
                    .serialize(DineroGuardado.CUENTA, cuenta -> !cuenta.estaVacia()).copyOnDeath().build());

    /** Las cartas que los NPCs le mandaron. */
    public static final Supplier<AttachmentType<Cartas>> CARTAS = DATOS_ANEXOS.register("cartas",
            () -> AttachmentType.builder(() -> new Cartas())
                    .serialize(CartasGuardadas.CODEC, cartas -> !cartas.todas().isEmpty()).copyOnDeath().build());

    /** Lo que ha hablado con cada personaje. */
    public static final Supplier<AttachmentType<Historial>> HISTORIAL = DATOS_ANEXOS.register("historial",
            () -> AttachmentType.builder(() -> new Historial())
                    .serialize(HistorialGuardado.CODEC, historial -> !historial.enOrden().isEmpty()).copyOnDeath().build());

    private static final DeferredRegister.Items OBJETOS = DeferredRegister.createItems(RebaliaMod.ID);
    private static final DeferredRegister.Blocks BLOQUES = DeferredRegister.createBlocks(RebaliaMod.ID);
    private static final DeferredRegister<CreativeModeTab> PESTANAS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, RebaliaMod.ID);

    /** De la que vale menos a la que vale más: «moneda_t1» a «moneda_t4». No se fabrican ni salen en cofres. */
    public static final List<DeferredItem<Moneda>> MONEDAS = IntStream.range(0, Monedas.TIERS)
            .mapToObj(tier -> OBJETOS.register(Reservados.MONEDA + (tier + 1), () -> new Moneda(tier))).toList();
    /** No se fabrica: se vende en una tienda, a lo que diga su archivo, o lo da /rebalia celular. */
    public static final DeferredItem<ObjetoCelular> CELULAR = OBJETOS.register("celular", () -> new ObjetoCelular());
    public static final DeferredBlock<BloqueCajero> CAJERO = BLOQUES.register("cajero", () -> new BloqueCajero());
    public static final DeferredBlock<BloqueBuzon> BUZON = BLOQUES.register("buzon", () -> new BloqueBuzon());

    static {
        OBJETOS.registerSimpleBlockItem(CAJERO);
        OBJETOS.registerSimpleBlockItem(BUZON);
        PESTANAS.register("rebalia", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.rebalia_mod"))
                .icon(() -> MONEDAS.getFirst().toStack())
                .displayItems((datos, salida) -> OBJETOS.getEntries().forEach(uno -> salida.accept(uno.get()))).build());
    }

    private Registros() {
    }

    static void registrar(IEventBus busDelMod) {
        ENTIDADES.register(busDelMod);
        SERIALIZADORES.register(busDelMod);
        DATOS_ANEXOS.register(busDelMod);
        OBJETOS.register(busDelMod);
        BLOQUES.register(busDelMod);
        PESTANAS.register(busDelMod);
        busDelMod.addListener((EntityAttributeCreationEvent evento) ->
                evento.put(NPC.get(), NpcEntity.atributos().build()));
    }
}
