package rebalia.mod;

import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.entidad.AparienciaEnRed;
import rebalia.mod.entidad.NpcEntity;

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

    private Registros() {
    }

    static void registrar(IEventBus busDelMod) {
        ENTIDADES.register(busDelMod);
        SERIALIZADORES.register(busDelMod);
        busDelMod.addListener((EntityAttributeCreationEvent evento) ->
                evento.put(NPC.get(), NpcEntity.atributos().build()));
    }
}
